# Claude AutoContinue

Android helper for attempting to resume a Claude conversation after a usage-limit message disappears.

## What it does
- Uses Android Accessibility Service after the user explicitly enables it.
- Looks for common Claude usage-limit messages.
- Waits for a configurable interval (15–60 minutes), opens Claude, and attempts to enter a continuation prompt into the visible conversation.
- Builds a debug APK through GitHub Actions.

## Important limitations
- This app does not bypass Claude's usage limits or access Anthropic's private reset-time data.
- It cannot guarantee that Claude will become available at a particular time.
- The Claude Android app's interface may change, and text/button detection may stop working.
- Android battery management and background restrictions can delay checks.
- It attempts to use the conversation Claude last opens; it cannot independently verify the conversation identity.
- Accessibility access is powerful. Enable it only if you understand and trust this app. The helper reads visible Claude screen text to detect the limit message.

## Build
GitHub Actions runs on pushes to `main` and can also be started manually from the Actions tab. Download the `claude-autocontinue-debug` artifact from a completed workflow run.

## Install
Install the APK on your Android phone. Open the app, set the continuation prompt and interval, then enable **Claude AutoContinue** in Android Accessibility settings. Open the exact Claude chat you want to continue. Test the behavior with supervision before relying on it.
