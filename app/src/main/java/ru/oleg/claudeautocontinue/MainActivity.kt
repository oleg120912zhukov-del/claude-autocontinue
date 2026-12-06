package ru.oleg.claudeautocontinue

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 28)
            gravity = Gravity.TOP
        }

        fun addText(text: String, size: Float = 16f) {
            layout.addView(TextView(this).apply {
                this.text = text
                textSize = size
                setPadding(0, 8, 0, 12)
            })
        }

        addText("Claude AutoContinue", 24f)
        addText("Помощник ждёт, пока Claude снова станет доступен, и пытается продолжить последний открытый чат.")
        addText("Текст продолжения:")
        val prompt = EditText(this).apply {
            setText(prefs.getString("prompt", DEFAULT_PROMPT))
            minLines = 4
            gravity = Gravity.TOP
            hint = "Введите команду для продолжения"
        }
        layout.addView(prompt, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

        val save = Button(this).apply {
            text = "Сохранить текст"
            setOnClickListener {
                prefs.edit().putString("prompt", prompt.text.toString()).apply()
                Toast.makeText(this@MainActivity, "Сохранено", Toast.LENGTH_SHORT).show()
            }
        }
        layout.addView(save)

        val interval = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            hint = "Интервал проверки в минутах (15–60)"
            setText(prefs.getInt("interval", 15).toString())
        }
        layout.addView(interval)

        layout.addView(Button(this).apply {
            text = "Сохранить интервал"
            setOnClickListener {
                val value = interval.text.toString().toIntOrNull()?.coerceIn(15, 60) ?: 15
                prefs.edit().putInt("interval", value).apply()
                interval.setText(value.toString())
                Toast.makeText(this@MainActivity, "Интервал: $value мин.", Toast.LENGTH_SHORT).show()
            }
        })

        layout.addView(Button(this).apply {
            text = "Включить службу специальных возможностей"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        addText("После включения службы откройте Claude и нужный диалог. Когда появится сообщение о лимите, помощник начнёт проверять доступность. Для работы Android может потребоваться разрешить фоновую работу.")
        addText("Ограничения: приложение не обходит лимиты Claude, не знает точное время сброса и может не распознать изменившийся интерфейс. Перед первым использованием проверьте работу под наблюдением.")

        setContentView(layout)
    }

    companion object {
        const val DEFAULT_PROMPT = "Продолжи выполнение задачи с того места, где остановился. Сначала кратко проверь контекст и уже сделанную работу, затем продолжай без повторения завершённых шагов."
    }
}
