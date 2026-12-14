# Fitness Widget App

A lightweight **Android 15+** (`minSdk = 35`) fitness tracker built with **Jetpack Compose**, **Material 3**, and **Jetpack Glance**, featuring separate **Steps** and **Water Intake** home-screen widgets with local SQLite history.

## Features

### Water Intake
- **Home-Screen Widget**: Circular wave progress gauge, 1 or 2 customizable quick-add pill buttons, last-logged timestamp, and Light/Dark mode support.
- **Customizable Buttons**: Choose 1 or 2 presets (`250 ml`, `500 ml`, `1 L`) or add custom presets (up to 5 total) from **Water Button Settings**.
- **Goal Slider**: Discrete horizontal slider with presets (`1L`, `2L`, `3L`, `4L`, `5L`, `7L`, `10L`).
- **Track Page**: **Day** (default), **Week**, and **Month** bar charts with goal percentages, progress summary cards, and timestamped daily logs (with delete confirmation).
- **Midnight Auto-Reset**: Archives daily totals in SQLite (`fitness_tracker.db`) and resets today's intake to `0 ml` at 12:00 AM.

### Steps
- **Hardware Step Counter**: Tracks actual steps using Android's `Sensor.TYPE_STEP_COUNTER` (requires `ACTIVITY_RECOGNITION` permission).
- **Home-Screen Widget**: Displays current steps, daily goal, percentage, and progress bar with Light/Dark mode support.
- **Goal Slider**: Discrete horizontal slider with presets (`2k`, `5k`, `8k`, `10k`, `12k`, `15k`, `20k`).
- **Track Page**: **Day**, **Week**, and **Month** bar charts, averages, and daily SQLite history (`steps_tracker.db`).

### General
- **Independent Themes**: Light Mode by default; toggle Light/Dark independently for the app, Steps widget, and Water widget.
- **One-Tap Widget Pinning**: Add either widget to your home screen directly from inside the app.
- **Haptic Feedback**: Tactile vibration feedback on widget actions and in-app controls.
- **Private Storage**: Local SQLite databases with `android:allowBackup="false"`.

## Project Structure

```text
FitnessWidgetApp/
└── app/src/main/java/com/example/fitnessapp/
    ├── MainActivity.kt               # Main dashboard, theme toggle, goal & reset dialogs
    ├── steps/
    │   ├── StepTracker.kt            # TYPE_STEP_COUNTER sensor & daily delta tracking
    │   ├── StepsDatabaseHelper.kt    # SQLite storage for daily step history
    │   ├── StepsTrackScreen.kt       # Steps Day/Week/Month stats & records UI
    │   └── StepsWidget.kt            # Glance home-screen Steps widget
    └── water/
        ├── MidnightResetReceiver.kt  # 12:00 AM reset BroadcastReceiver
        ├── WaterDatabaseHelper.kt    # SQLite storage for daily totals & timestamped logs
        ├── WaterPrefs.kt             # Preferences, haptics, and widget gauge rendering
        ├── WaterSettingsScreen.kt    # Water preset button selector & custom presets
        ├── WaterTrackScreen.kt       # Water Day/Week/Month stats & logs UI
        └── WaterWidget.kt            # Glance home-screen Water widget
```

## Requirements
- **Android 15+** (API 35)
- **JDK 17**

## Build & Install

```bash
# Build minified release APK (~2.8 MB)
./gradlew assembleRelease

# Build debug APK
./gradlew assembleDebug

# Build and install debug APK to connected device
./gradlew installDebug
```

The minified release APK is generated at:
`app/build/outputs/apk/release/app-release.apk`
