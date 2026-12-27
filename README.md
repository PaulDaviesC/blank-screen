# Blank Screen

A lightweight, offline Android home screen launcher. Every app is plain monochrome text — no logos, icons, badges, or widgets. During scheduled focus hours the scrollable app list disappears, so opening an app means typing its name.

Architecture, mode behaviour, and defaults are documented in [docs/TECHNICAL_DESIGN.md](docs/TECHNICAL_DESIGN.md).

## Requirements

- Android 8.0+ (`minSdk = 26`, `targetSdk = 35`)
- JDK 17 or newer
- Android SDK with platform 35 and build-tools 35.0.0

Blank Screen requests **no runtime or dangerous permissions** and does not declare `android.permission.INTERNET`. Settings stay on device: `android:allowBackup="false"`, with DataStore excluded from cloud backup and device transfer.

The merged debug manifest may include `com.blankscreen.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. That is an app-private signature permission added by AndroidX for `RECEIVER_NOT_EXPORTED` dynamic receivers. It is not a runtime or dangerous permission and does not grant network access.

## Build

From the repository root:

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Install and sideload

1. Enable **Install unknown apps** for the file manager or `adb` host you are using.
2. Install the debug APK:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

3. Open **Blank Screen** from the current launcher (the sideload build includes `CATEGORY_LAUNCHER` so it can be started before it is the default home app).
4. On Android 10+, the first launch asks once to set Blank Screen as the default Home app. If that prompt is cancelled, open **Settings** and tap **Set as Default Launcher**, or use the system home-app picker.
5. Press the system Home button and confirm Blank Screen as the default.

To return to another launcher later, open the system home settings again and pick a different home app.

## Using the launcher

- **Normal Mode:** clock, date, pinned favourites, Phone and Camera shortcuts, and an alphabetical plain-text app list. Long-press an app to pin or unpin it.
- **Focus Mode:** the app list is hidden. Search results appear only after the configured number of characters (default 2). Schedules and the manual Focus Mode toggle live in Settings.
- **Favourites:** pin, unpin, and reorder from Settings, including during Focus Mode after the search threshold is met.
- **Home button / Back:** Home returns to the Blank Screen home surface. Back leaves Settings or the app list; Back on Home stays on the launcher.
- **Home Launcher Outside Focus:** In Settings, pick another installed Home app. When Focus Mode is off, pressing Home opens that launcher. Open Blank Screen from the other launcher's app list to reach Settings. Choose **None (use Blank Screen)** to keep Blank Screen on Home at all times.

## Tests

JVM unit tests cover the focus schedule engine (half-open windows, overnight wrap-around, Sunday-to-Monday carryover, overlaps, manual override, validation), diacritic-insensitive search, combining-mark queries, timezone-aware clocks, favourite pruning, mode transitions, Home routing, fallback launcher filtering, and DataStore persistence including atomic updates, clamping, and corruption fallback:

```bash
./gradlew testDebugUnitTest
```
