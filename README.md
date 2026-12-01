# A Tools

Android toolbox app built with Kotlin and Jetpack Compose.

## Current features

- **Countdown tab**: Configure repeat count (N), work seconds (M), and rest seconds (X). Each round counts down M seconds, followed by X seconds of rest (except the final round). Short local clips from `res/raw` are played on each tick via pre-warmed MediaPlayers: the work phase speaks 5, 4, 3, 2, 1 then "完成" at zero, and the rest phase speaks 3, 2, 1 then "开始" at zero. The voice stays in lockstep with the displayed number. Pausing freezes the countdown. The elapsed running time (excluding pauses) is shown under the main timer. Supports start, pause/resume, and stop/reset.

- **Charging tab**: Keep a list of devices that need periodic charging. Add a device by taking a photo (cropped to a small icon), entering a name, or either one — at least one is required. Devices are stored in a local SQLite database. The list shows each device's last charge time and supports sorting by most/least recently charged. Tap "已充电" to log a charge in one step. Open a device to see its full charge history, edit its name/photo, or delete it. Photos are stored in app-internal storage.
- **Settings tab**: Placeholder for future features.

## Build

```bash
./gradlew assembleDebug
```
