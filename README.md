# A Tools

Android toolbox app built with Kotlin and Jetpack Compose.

## Current features

- **Countdown tab**: Configure repeat count (N), work seconds (M), and rest seconds (X). Each round counts down M seconds, followed by X seconds of rest (except the final round). Short local clips from `res/raw` are played on each tick via pre-warmed MediaPlayers: the work phase speaks 5, 4, 3, 2, 1 then "完成" at zero, and the rest phase speaks 3, 2, 1 then "开始" at zero. The voice stays in lockstep with the displayed number. Pausing freezes the countdown. The elapsed running time (excluding pauses) is shown under the main timer. Supports start, pause/resume, and stop/reset.

- **Charging tab**: Keep a list of devices that need periodic charging. Add a device by taking a photo (cropped to a small icon), entering a name, or either one — at least one is required. Devices are stored in a local SQLite database. The list shows each device's last charge time and supports sorting by most/least recently charged. Tap "充电" to log a charge in one step (disabled once charged today). Open a device to see its full charge history, edit its name/photo, or delete it. Photos are stored in app-internal storage.
- **Thoughts tab**: Quickly capture the idea on your mind. The page opens ready to type; add text, use voice input (system speech-to-text, text only — no audio kept), and/or take a photo. Each thought is one record in a local SQLite database, tagged with its timestamp and best-effort location (GPS coordinates plus a Chinese address when reverse geocoding succeeds). Search across text and locations. Long-press to select multiple thoughts for one-tap copy or share (WeChat preferred). Export/import all thoughts as a plain-text file with TAB-separated fields. Edit or delete individual thoughts from the detail screen.

## Build

```bash
./gradlew assembleDebug
```
