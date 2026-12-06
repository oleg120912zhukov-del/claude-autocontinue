package ru.oleg.claudeautocontinue

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ClaudeAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    private var waiting = false
    private var retryRunnable: Runnable? = null
    private var lastAttempt = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        waiting = prefs.getBoolean("waiting", false)
        if (waiting) scheduleRetry()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.packageName?.toString() != CLAUDE_PACKAGE) return
        val root = rootInActiveWindow ?: return
        val screenText = collectText(root).lowercase()

        if (containsLimitMessage(screenText)) {
            if (!waiting) {
                waiting = true
                prefs.edit().putBoolean("waiting", true).apply()
            }
            scheduleRetry()
            return
        }

        if (waiting && screenText.isNotBlank()) {
            val now = System.currentTimeMillis()
            if (now - lastAttempt > 20_000L) {
                lastAttempt = now
                handler.postDelayed({ tryContinue() }, 1800L)
            }
        }
    }

    private fun collectText(node: AccessibilityNodeInfo): String {
        val out = StringBuilder()
        fun walk(n: AccessibilityNodeInfo) {
            n.text?.let { out.append(it).append(' ') }
            n.contentDescription?.let { out.append(it).append(' ') }
            for (i in 0 until n.childCount) n.getChild(i)?.let { child ->
                walk(child)
                child.recycle()
            }
        }
        walk(node)
        return out.toString()
    }

    private fun containsLimitMessage(text: String): Boolean {
        val phrases = listOf(
            "usage limit", "limit reached", "you've reached", "try again later",
            "лимит использования", "достигнут лимит", "попробуйте позже"
        )
        return phrases.any { text.contains(it) }
    }

    private fun scheduleRetry() {
        if (!waiting || retryRunnable != null) return
        val minutes = prefs.getInt("interval", 15).coerceIn(15, 60)
        retryRunnable = Runnable {
            retryRunnable = null
            if (waiting) {
                val launch = packageManager.getLaunchIntentForPackage(CLAUDE_PACKAGE)
                if (launch != null) {
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launch)
                }
                handler.postDelayed({
                    val root = rootInActiveWindow
                    val text = root?.let { collectText(it).lowercase() }.orEmpty()
                    if (text.isNotBlank() && !containsLimitMessage(text)) {
                        tryContinue()
                    } else {
                        scheduleRetry()
                    }
                }, 7000L)
            }
        }
        handler.postDelayed(retryRunnable!!, minutes * 60_000L)
    }

    private fun tryContinue() {
        if (!waiting) return
        val root = rootInActiveWindow ?: run {
            scheduleRetry()
            return
        }
        val screenText = collectText(root).lowercase()
        if (containsLimitMessage(screenText)) {
            scheduleRetry()
            return
        }

        val input = findEditable(root)
        if (input == null) {
            scheduleRetry()
            return
        }

        val message = prefs.getString("prompt", MainActivity.DEFAULT_PROMPT).orEmpty()
        val args = android.os.Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, message)
        }
        val set = input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (!set) {
            scheduleRetry()
            return
        }

        handler.postDelayed({
            val latest = rootInActiveWindow
            if (latest != null && !containsLimitMessage(collectText(latest).lowercase())) {
                val send = findSendButton(latest)
                if (send != null && send.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    waiting = false
                    prefs.edit().putBoolean("waiting", false).apply()
                    retryRunnable?.let { handler.removeCallbacks(it) }
                    retryRunnable = null
                } else {
                    scheduleRetry()
                }
            }
        }, 1200L)
    }

    private fun findEditable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isEditable && node.isEnabled) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findEditable(child)
            if (found != null) return found
        }
        return null
    }

    private fun findSendButton(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        val label = ((node.text?.toString() ?: "") + " " +
            (node.contentDescription?.toString() ?: "")).lowercase()
        if (node.isClickable && node.isEnabled &&
            (label.contains("send") || label.contains("отправить") ||
                node.viewIdResourceName?.contains("send", true) == true)) return node

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findSendButton(child)
            if (found != null) return found
        }
        return null
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        retryRunnable?.let { handler.removeCallbacks(it) }
        super.onDestroy()
    }

    companion object {
        private const val CLAUDE_PACKAGE = "com.anthropic.claude"
    }
}
