# Blank Screen

A lightweight, offline Android home screen launcher. Every app is plain monochrome text — no logos, icons, badges, or widgets. During scheduled focus hours the scrollable app list disappears, so opening an app means typing its name.

Product requirements are in [docs/PRD.md](docs/PRD.md). Architecture and implementation details are in [docs/TECHNICAL_DESIGN.md](docs/TECHNICAL_DESIGN.md). Fast Home handoff outside Focus Mode is described in [docs/FAST_HANDOFF_DESIGN.md](docs/FAST_HANDOFF_DESIGN.md).

## Requirements

- Android 8.0+ (`minSdk = 26`, `targetSdk = 35`)
- JDK 17 or newer
- Android SDK with platform 35 and build-tools 35.0.0

Blank Screen does not declare `android.permission.INTERNET`. Settings stay on device: `android:allowBackup="false"`, with DataStore excluded from cloud backup and device transfer.

On Android 13+, Blank Screen may request the optional `POST_NOTIFICATIONS` permission so it can show a persistent Focus Mode notification with **Turn off for this session**. If that permission is denied, the launcher still works.

The merged debug manifest may include an app-private signature permission such as `com.blankscreen.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. AndroidX adds that for `RECEIVER_NOT_EXPORTED` dynamic receivers. It is not a runtime or dangerous permission and does not grant network access.

Debug builds use application id `com.blankscreen.debug` and the launcher label **Blank Screen (Debug)**, so they can be installed beside a production `com.blankscreen` release.

## Download & Install

Download the latest signed APK from [the latest GitHub Release](https://github.com/PaulDaviesC/blank-screen/releases/latest).

1. Enable **Install unknown apps** for the browser or file manager you are using.
2. Download `blank-screen-vX.Y.Z-release.apk`. All published releases are signed release builds of `com.blankscreen`.
3. Open the APK and install it.
4. Open **Blank Screen** from the current launcher (the sideload build includes `CATEGORY_LAUNCHER` so it can be started before it is the default home app).
5. On Android 10+, the first launch asks once to set Blank Screen as the default Home app. If that prompt is cancelled, open **Settings** and tap **Set as Default Launcher**, or use the system home-app picker.
6. Press the system Home button and confirm Blank Screen as the default.

Each release also includes `SHA256SUMS.txt` so you can verify the APK:

```bash
sha256sum -c SHA256SUMS.txt
```

If you have an earlier debug-signed or differently signed Blank Screen, uninstall it once before installing the first release-signed APK. This resets local Focus schedules and settings. Later releases upgrade in place. See the [release process](docs/release-process.md#installing-and-upgrading) for details.

To return to another launcher later, open the system home settings again and pick a different home app.

## Build

From the repository root:

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is written to:

```text
app/build/outputs/apk/debug/app-debug.apk
```

Install a local debug build with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

That debug APK installs as `com.blankscreen.debug` and does not replace a production `com.blankscreen` install.

Release builds enable R8 minification and resource shrinking. `versionName` and `versionCode` default to `1.0.0` and `1`, and can be overridden with the `RELEASE_VERSION_NAME` and `RELEASE_VERSION_CODE` environment variables or Gradle properties.

## Cutting a Release & Signing Setup

Every push or merge to `main` automatically runs the unit tests and publishes a signed APK, AAB, and checksums through [`.github/workflows/release.yml`](.github/workflows/release.yml). Pushes that only change `docs/**` or Markdown files do not publish a release. You can also start **Release Android app** manually from the Actions tab. The workflow fails if the signing secrets are missing and never publishes a debug fallback.

See [docs/release-process.md](docs/release-process.md) for the full release process, including versioning, signing and backup, signed laptop builds, verification, installation, and troubleshooting.

## Using the launcher

- **Normal Mode:** clock, date, pinned favourites, Phone and Camera shortcuts, and an alphabetical plain-text app list. Long-press an app to pin or unpin it.
- **Focus Mode:** the app list is hidden. Search results appear only after 2 characters are typed. Each schedule can use different hours for each weekday.
- **Turn off for this session:** while Focus Mode is active, use the notification action or Settings to pause Focus until the current session ends. The next scheduled session starts automatically. **Resume Focus** restores the current window.
- **Favourites:** pin, unpin, and reorder from Settings, including during Focus Mode after the search threshold is met.
- **Home button / Back:** Home returns to the Blank Screen home surface. Back leaves Settings or the app list; Back on Home stays on the launcher.
- **Home Launcher Outside Focus:** In Settings, pick another installed Home app. When Focus Mode is off, pressing Home opens that launcher. Open Blank Screen from the other launcher's app list to reach Settings. Choose **None (use Blank Screen)** to keep Blank Screen on Home at all times.

## Tests

JVM unit tests cover the focus schedule engine (per-day windows, overnight wrap-around, session end, suppression), diacritic-insensitive search, DataStore persistence, Home routing, fast-handoff cache synchronization, and favourite reordering:

```bash
./gradlew testDebugUnitTest
```
