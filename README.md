# A Tools

Android toolbox app built with Kotlin and Jetpack Compose.

## Current features

- **Countdown tab**: Configure repeat count (N), work seconds (M), and rest seconds (X). Each round counts down M seconds, followed by X seconds of rest (except the final round). Short local clips from `res/raw` are played on each tick via pre-warmed MediaPlayers: the work phase speaks 5, 4, 3, 2, 1 then "完成" at zero, and the rest phase speaks 3, 2, 1 then "开始" at zero. The voice stays in lockstep with the displayed number. Pausing freezes the countdown. The elapsed running time (excluding pauses) is shown under the main timer. Supports start, pause/resume, and stop/reset.

- **Tools / Settings tabs**: Placeholders for future features.

## Build

```bash
./gradlew assembleDebug
```
