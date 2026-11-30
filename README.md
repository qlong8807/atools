# A Tools

Android toolbox app built with Kotlin and Jetpack Compose.

## Current features

- **Countdown tab**: Configure repeat count (N), work seconds (M), and rest seconds (X). Each round counts down M seconds, followed by X seconds of rest (except the final round). Two local clips from `res/raw` are played at the right moment: `countdown_finish` ("5 4 3 2 1 完成", one word per second) starts when 5 seconds remain in the work phase, and `countdown_start` ("3 2 1 开始", one word per second) starts when 3 seconds remain in the rest phase. Pausing freezes both the countdown and the clip. The elapsed running time (excluding pauses) is shown under the main timer. Supports start, pause/resume, and stop/reset.

- **Tools / Settings tabs**: Placeholders for future features.

## Build

```bash
./gradlew assembleDebug
```
