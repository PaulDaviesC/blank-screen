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

Download the latest APK from [GitHub Releases](https://github.com/PaulDaviesC/blank-screen/releases/latest).

1. Enable **Install unknown apps** for the browser or file manager you are using.
2. Download `blank-screen-vX.Y.Z-release.apk` when a signed release is available. Until the repository signing secrets are configured, releases publish `blank-screen-vX.Y.Z-debug.apk` instead.
3. Open the APK and install it.
4. Open **Blank Screen** from the current launcher (the sideload build includes `CATEGORY_LAUNCHER` so it can be started before it is the default home app).
5. On Android 10+, the first launch asks once to set Blank Screen as the default Home app. If that prompt is cancelled, open **Settings** and tap **Set as Default Launcher**, or use the system home-app picker.
6. Press the system Home button and confirm Blank Screen as the default.

Each release also includes `SHA256SUMS.txt` so you can verify the APK:

```bash
sha256sum -c SHA256SUMS.txt
```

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

GitHub Releases are built by [`.github/workflows/release.yml`](.github/workflows/release.yml) when a `v*` tag is pushed, or when the **Release** workflow is started from the Actions tab with a version such as `v0.1.0`.

### Generate a local release keystore

Create the keystore once and keep the `.jks` file plus its passwords in a password manager and a local backup. GitHub Actions secrets are write-only: after you save them, GitHub cannot show or download the keystore or passwords again. Laptop builds of the same signed APK need that local copy.

```bash
keytool -genkeypair -v \
  -keystore blank-screen-release.jks \
  -alias blank-screen \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -storetype JKS
```

Use `-storetype JKS` if you want a key password that differs from the keystore password. Newer JDKs default to PKCS12, which requires those two passwords to match.

Do not commit the `.jks` or `.keystore` file. Both patterns are ignored by git.

Encode the keystore for GitHub:

```bash
base64 -w 0 blank-screen-release.jks
```

On macOS, use `base64 -i blank-screen-release.jks` instead.

### GitHub repository secrets

In the repository, open **Settings → Secrets and variables → Actions** and add:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64 encoding of the `.jks` file |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Key alias, for example `blank-screen` |
| `ANDROID_KEY_PASSWORD` | Key password |

Until all four secrets exist, the release workflow still publishes an installable debug-signed APK and says so in the release notes.

### Build a signed release on a laptop

Use the same keystore locally. Export the environment variables, or put the matching Gradle properties in `~/.gradle/gradle.properties` (never in the repository):

```properties
blankscreen.keystorePath=/absolute/path/to/blank-screen-release.jks
blankscreen.keystorePassword=...
blankscreen.keyAlias=blank-screen
blankscreen.keyPassword=...
```

Environment variables take precedence:

```bash
export ANDROID_KEYSTORE_PATH=/absolute/path/to/blank-screen-release.jks
export ANDROID_KEYSTORE_PASSWORD=...
export ANDROID_KEY_ALIAS=blank-screen
export ANDROID_KEY_PASSWORD=...
export RELEASE_VERSION_NAME=0.1.0
export RELEASE_VERSION_CODE=100
./gradlew assembleRelease
```

The signed APK is written to `app/build/outputs/apk/release/app-release.apk`. If any signing value is missing or the keystore file is absent, `assembleRelease` still succeeds and produces an unsigned APK so debug builds and CI checks keep working.

### Tag and publish

```bash
git tag v0.1.0
git push origin v0.1.0
```

You can also open **Actions → Release → Run workflow** and enter `v0.1.0`. The workflow stamps the APK with that version (`v0.1.0` becomes `versionName` `0.1.0` and `versionCode` `100`), attaches the APK and `SHA256SUMS.txt`, and publishes the GitHub Release.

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
