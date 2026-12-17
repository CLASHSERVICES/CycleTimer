# Cycle Timer 1.2

Independent Android timer. This app does not control other apps or automate account activity.

Features:
- Save an interval from 1 to 10080 minutes.
- Optional automatic repeat after each completed interval.
- Start/restart, pause, resume, and stop.
- Foreground notification with remaining time.
- Supports Android 6.0+ (minSdk 23).

Build:
- Push this project to GitHub.
- GitHub Actions builds a debug APK on each push to `main`.
- Download the `CycleTimer-v1.2-debug` artifact from the successful workflow run.

Note: The timer service is designed to keep running while the Android process is alive. Android battery/background restrictions may still affect it; whitelist the app from battery optimization if the emulator exposes that setting.
