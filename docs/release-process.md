# Blank Screen release process

[Blank Screen](https://github.com/PaulDaviesC/blank-screen) publishes signed Android releases to [GitHub Releases](https://github.com/PaulDaviesC/blank-screen/releases) through [`.github/workflows/release.yml`](../.github/workflows/release.yml). The default branch is `main`. Each release contains three files:

- `blank-screen-v<version>-release.apk`: the file Android users download and install directly.
- `blank-screen-v<version>-release.aab`: the Android App Bundle used by app stores. Users cannot install an AAB directly on a phone.
- `SHA256SUMS.txt`: SHA-256 checksums of the APK and AAB, used to check that downloaded files are intact.

The release application ID is `com.blankscreen`, and the app requires Android 8.0 (API 26) or newer. Release builds enable R8 minification and resource shrinking.

## When a release runs

### Automatic releases

Every push or merged pull request to `main` starts a release, unless every changed file is covered by the workflow's `paths-ignore` rules, `['docs/**', '**/*.md']`:

- `docs/**`: everything under the `docs/` directory, including this document, the PRD, and the technical design.
- `**/*.md`: Markdown files anywhere in the repository, such as the root `README.md`.

If a push changes both documentation and other files, such as app code, Gradle configuration, or the workflow itself, it still starts a release. Pushes to other branches and pull requests that have not been merged do not start this workflow. Pushing a `v*` tag no longer starts a release; the workflow creates its own tags. Keep documentation-only changes in a separate push to avoid publishing an unnecessary release.

### Manual releases

1. Open the repository on GitHub and go to **Actions** → **Release Android app**.
2. Click **Run workflow** and select the `main` branch. The release job only runs on `main`.
3. Optionally enter a `version_name`, such as `1.1.0`, without a leading `v`. Leave it empty to use the automatic version name.
4. Click **Run workflow**.

With the GitHub CLI:

```bash
# Use the automatic version name
gh workflow run release.yml --repo PaulDaviesC/blank-screen --ref main

# Use a custom version name
gh workflow run release.yml --repo PaulDaviesC/blank-screen --ref main -f version_name=1.1.0
```

A custom version must contain three numeric parts, for example `1.1.0`, and must be newer than every existing version.

Manual runs ignore the path filters and can release documentation-only changes.

### Pull request checks

[`.github/workflows/ci.yml`](../.github/workflows/ci.yml) runs `./gradlew testDebugUnitTest assembleDebug` on every pull request and every push to `main`, including documentation-only pushes. It has read-only repository permissions, does not use the release signing secrets, and does not publish releases.

### Concurrency

All runs share the `release-main` concurrency group with `cancel-in-progress: false`, so a new push does not cancel a release that is already running. By default, GitHub keeps only one additional run pending in this group. If several more pushes arrive while a release is running, the newest pending run replaces the older pending one. The newest commit on `main` includes the earlier changes, so its release still contains them.

## What the workflow does

1. Checks out the commit and checks that all four signing secrets exist. If any secret is missing, the workflow fails immediately. It never falls back to a debug or unsigned build.
2. Sets up JDK 17 (Temurin), Gradle 8.11.1 through the committed wrapper, and Android SDK Platform 35 with Build Tools 35.0.0 on Ubuntu.
3. Runs the unit tests with `./gradlew testDebugUnitTest` and prints a summary. If any test fails, the workflow stops and publishes nothing.
4. Computes the version code and version name.
5. Decodes the signing keystore into a private temporary file outside the repository.
6. Builds the signed APK and AAB with `./gradlew assembleRelease bundleRelease`.
7. Renames both files and verifies their signatures against the expected certificate. It also checks the APK's package name and version with `aapt2` and rejects debuggable APKs.
8. Generates and checks `SHA256SUMS.txt`.
9. Creates the GitHub Release tagged `v<versionName>` at the commit that was built, attaches the APK, AAB, and checksums, and generates release notes.
10. Deletes the temporary keystore, whether the job succeeded or failed.

The workflow uses the built-in `GITHUB_TOKEN`. Only the release job has `contents: write` permission to publish releases.

## Versioning

The version settings are in [`app/build.gradle.kts`](../app/build.gradle.kts). Local builds default to version `1.0.0`, with `versionCode` 1.

| Value | GitHub Actions | Local default |
| --- | --- | --- |
| `versionCode` | `1 + GITHUB_RUN_NUMBER`, or one more than the highest previously published code, whichever is greater | `1` |
| `versionName` | Manual `version_name` if provided; otherwise `1.0.<GITHUB_RUN_NUMBER>` | `1.0.0` |

`GITHUB_RUN_NUMBER` counts runs of this workflow, including manual and failed runs, so version names can skip numbers. The first automated release was [`v1.0.1`](https://github.com/PaulDaviesC/blank-screen/releases/tag/v1.0.1), with `versionCode` 2.

Android uses `versionCode` to determine whether a build can upgrade an installed app. Each release's notes include an HTML comment recording its `versionCode`, which later runs read as a fallback if the workflow's run counter resets. Do not remove that comment when editing release notes.

A custom `version_name` changes only the displayed version and the release tag. It must be newer than all existing versions; a lower, equal, or invalid version fails the workflow. If a custom version makes the next automatic `1.0.<run number>` name equal to or older than the latest version, the workflow increments the patch number of the latest version instead. For example, after a manual `1.1.0`, the next automatic release would normally be `1.1.1`.

To override the version locally, use environment variables or Gradle properties:

```bash
RELEASE_VERSION_CODE=100 RELEASE_VERSION_NAME=1.3.0 ./gradlew assembleRelease bundleRelease

# Or with Gradle properties
./gradlew assembleRelease bundleRelease -PRELEASE_VERSION_CODE=100 -PRELEASE_VERSION_NAME=1.3.0
```

Environment variables take precedence over Gradle properties. Gradle rejects a `RELEASE_VERSION_CODE` that is not an integer between 1 and 2100000000. Avoid installing locally built releases with an unusually high `versionCode` on users' devices, because later automated releases must have a higher code to upgrade them.

## Signing

All public releases are signed with the same key. Because Blank Screen is distributed directly through GitHub Releases, this key is the app's permanent signing identity. It was created for the first automated GitHub Release.

- Keystore type: JKS, containing a 2048-bit RSA key
- Certificate subject: `CN=Paul Davies C, O=BlankScreen, L=India, C=IN`
- Key alias: `blank-screen-upload`
- Certificate SHA-256 fingerprint: `CE:E8:86:BC:DE:43:D5:2B:04:07:F8:36:C6:93:49:53:77:FC:15:C4:0A:2B:24:36:21:A2:9F:08:6C:A7:D8:8C`
- Certificate SHA-1 fingerprint: `E7:A5:B1:05:56:69:2A:5B:54:72:00:97:40:90:8E:03:74:0A:EC:40`
- Certificate validity: 10,000 days from December 29, 2026, expiring in May 2054

These certificate fingerprints are public and safe to share. The keystore and its passwords are private. Despite the word "upload" in the file name and alias, this is the key that signs the APKs users install directly.

Android installs an update over an existing app only if both the application ID and the signing certificate match. If this key is lost, existing users cannot receive updates signed with a new key without uninstalling the app, which deletes their local schedules, favourites, and settings.

### GitHub Actions secrets

The workflow reads four repository secrets, stored under **Settings** → **Secrets and variables** → **Actions**:

| Secret | Contents |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | The `.jks` keystore file, encoded as a single line of Base64 |
| `ANDROID_KEY_ALIAS` | The alias of the signing key, `blank-screen-upload` |
| `ANDROID_KEYSTORE_PASSWORD` | The password that opens the keystore |
| `ANDROID_KEY_PASSWORD` | The password that unlocks the signing key |

GitHub does not allow secret values to be read back after they are saved. GitHub Actions secrets are write-only and are therefore **not** a backup of the key.

### Backing up the key

The private signing files are stored outside the repository on the original build machine:

- `/workspace/blank-screen-release/blank-screen-upload-keystore.jks`
- `/workspace/blank-screen-release/keystore.properties`

The directory has permissions `700`, and both files have permissions `600`. The same directory also contains `fingerprints.txt`, which holds the public certificate fingerprints.

1. Copy the original `blank-screen-upload-keystore.jks` file and its `keystore.properties` file to your own secure storage. The properties file contains `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`. The keystore and key have separate passwords.
2. Save both the keystore file and its passwords and alias in a password manager that supports file attachments, such as 1Password or Bitwarden. Protect that account with a strong password and two-factor authentication.
3. Keep a second, encrypted offline backup, for example on an encrypted USB drive stored somewhere safe. An encrypted archive can be created with GPG:

   ```bash
   (
     set -euo pipefail
     umask 077
     tar -C /workspace/blank-screen-release -cf - blank-screen-upload-keystore.jks keystore.properties \
       | gpg --symmetric --cipher-algo AES256 -o "$HOME/blank-screen-signing-backup.tar.gpg"
   )
   ```

   Store the archive's passphrase separately in your password manager, then move the encrypted archive to offline storage.
4. Verify a backup by checking its public certificate fingerprint:

   ```bash
   keytool -list -v -keystore ~/.android/keystores/blank-screen-upload-keystore.jks -alias blank-screen-upload
   ```

   `keytool` prompts for the keystore password. Compare the `SHA256` and `SHA1` lines with the fingerprints above.

Never commit the keystore, its Base64 encoding, or its passwords to Git, and never paste them into issues, pull requests, or chat. The repository's `.gitignore` excludes `*.jks`, `*.keystore`, and `keystore.properties`, but keep signing files outside the repository anyway. Do not enable shell tracing (`set -x`) in a script that handles these credentials.

### Restoring the GitHub Actions secrets

If the secrets need to be recreated, upload them from your backup through standard input so the values do not appear in command history. The following Bash commands prompt for the passwords without displaying them:

```bash
(
  set -euo pipefail
  KEYSTORE="$HOME/.android/keystores/blank-screen-upload-keystore.jks"
  REPO=PaulDaviesC/blank-screen

  base64 < "$KEYSTORE" | tr -d '\n' | gh secret set ANDROID_KEYSTORE_BASE64 --repo "$REPO"
  printf '%s' 'blank-screen-upload' | gh secret set ANDROID_KEY_ALIAS --repo "$REPO"

  read -r -s -p "Keystore password: " STORE_PASSWORD; echo
  read -r -s -p "Key password: " KEY_PASSWORD; echo
  printf '%s' "$STORE_PASSWORD" | gh secret set ANDROID_KEYSTORE_PASSWORD --repo "$REPO"
  printf '%s' "$KEY_PASSWORD" | gh secret set ANDROID_KEY_PASSWORD --repo "$REPO"
)
gh secret list --repo PaulDaviesC/blank-screen
```

### Signing configuration

Gradle resolves each signing value separately, in this order:

| Priority | Keystore path | Keystore password | Key alias | Key password |
| --- | --- | --- | --- | --- |
| 1. Environment variable | `ANDROID_KEYSTORE_PATH` | `ANDROID_KEYSTORE_PASSWORD` | `ANDROID_KEY_ALIAS` | `ANDROID_KEY_PASSWORD` |
| 2. Gradle property | `blankscreen.keystorePath` | `blankscreen.keystorePassword` | `blankscreen.keyAlias` | `blankscreen.keyPassword` |
| 3. Properties file | `storeFile` | `storePassword` | `keyAlias` | `keyPassword` |

Gradle properties can be passed with `-P` or stored in `~/.gradle/gradle.properties`. The properties file is either:

1. An explicit file specified with `-PkeystoreProperties=/path/to/keystore.properties` or the `ANDROID_KEYSTORE_PROPERTIES` environment variable. The Gradle property takes precedence over the environment variable. If the specified file does not exist, Gradle fails.
2. Otherwise, `keystore.properties` in the repository root, if present.

A properties file may also use the `blankscreen.*` names instead of `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`. Relative `storeFile` paths are resolved from the repository root. Absolute paths are recommended for keystores stored outside the repository.

The release signing configuration is applied only when all four values are present and the keystore file exists. If none is configured, debug builds and unit tests still work, and a local release build produces an unsigned APK named `app-release-unsigned.apk` and an unsigned AAB. The automated workflow fails rather than publishing an unsigned, debug, or incorrectly signed release.

### Building on a laptop

Install JDK 17 and the Android SDK with Android SDK Platform 35 and Build Tools 35.0.0. Set `ANDROID_HOME` to the SDK location, or create an untracked `local.properties` file containing `sdk.dir=...`. Clone the repository and use its committed Gradle wrapper.

For a debug build, no release signing configuration is needed:

```bash
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

For a signed release, copy the backed-up keystore to a private location outside the repository:

```bash
mkdir -p ~/.android/keystores
chmod 700 ~/.android/keystores
cp /path/to/backup/blank-screen-upload-keystore.jks ~/.android/keystores/blank-screen-upload-keystore.jks
chmod 600 ~/.android/keystores/blank-screen-upload-keystore.jks
```

Copy the backed-up properties file to `~/.android/keystores/blank-screen-keystore.properties`, restrict it with `chmod 600`, and edit its `storeFile` value to the keystore's location on that laptop:

```properties
storeFile=/home/YOUR_USER/.android/keystores/blank-screen-upload-keystore.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=blank-screen-upload
keyPassword=YOUR_KEY_PASSWORD
```

Then build from the root of the repository:

```bash
./gradlew --no-daemon testDebugUnitTest assembleRelease bundleRelease \
  -PkeystoreProperties="$HOME/.android/keystores/blank-screen-keystore.properties"
```

You can instead save the same file as `keystore.properties` in the repository root, which Gradle reads automatically.

Alternatively, run the following in Bash. It prompts for both passwords and passes them through environment variables without placing them on the command line:

```bash
(
  set -euo pipefail
  read -r -s -p "Keystore password: " ANDROID_KEYSTORE_PASSWORD; echo
  read -r -s -p "Key password: " ANDROID_KEY_PASSWORD; echo
  export ANDROID_KEYSTORE_PATH="$HOME/.android/keystores/blank-screen-upload-keystore.jks"
  export ANDROID_KEY_ALIAS=blank-screen-upload
  export ANDROID_KEYSTORE_PASSWORD ANDROID_KEY_PASSWORD
  export RELEASE_VERSION_CODE=100
  export RELEASE_VERSION_NAME=1.3.0

  ./gradlew --no-daemon testDebugUnitTest assembleRelease bundleRelease
)
```

The example version, `100` / `1.3.0`, must be changed to the version you want. Remove the two `RELEASE_VERSION` lines to build with the local defaults.

The properties file uses the Java properties format. If a password contains a backslash or begins with a space, escape that character with a backslash.

The outputs are:

- `app/build/outputs/apk/release/app-release.apk`
- `app/build/outputs/bundle/release/app-release.aab`

A local build does not publish a GitHub Release. Prefer the automated workflow for publishing, because it verifies the artifacts and keeps version numbers consistent. If you manually publish a local build, verify both files, generate checksums, and include the `<!-- blank-screen-version-code: N -->` comment in the release notes, replacing `N` with the published `versionCode`, so subsequent automated releases use a higher code.

## Verifying a release

Download the release assets into an empty directory:

```bash
gh release download v1.0.1 --repo PaulDaviesC/blank-screen \
  --pattern '*.apk' --pattern '*.aab' --pattern 'SHA256SUMS.txt'
```

Replace `v1.0.1` with the version you want. Check the downloaded files:

```bash
sha256sum --check SHA256SUMS.txt
```

On macOS, use `shasum -a 256 --check SHA256SUMS.txt`. Both files should report `OK`.

Verify the APK signature and certificate:

```bash
"$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --verbose --print-certs blank-screen-v1.0.1-release.apk
```

The `Signer #1 certificate SHA-256 digest` must match the SHA-256 fingerprint listed above, ignoring letter case and colons. Check the package and version with:

```bash
"$ANDROID_HOME/build-tools/35.0.0/aapt2" dump badging blank-screen-v1.0.1-release.apk | sed -n '1p'
```

The output should show `name='com.blankscreen'`.

Verify the AAB with:

```bash
jarsigner -verify blank-screen-v1.0.1-release.aab
keytool -printcert -jarfile blank-screen-v1.0.1-release.aab
```

`jarsigner` should report `jar verified.`, and the certificate fingerprints should match those above. Warnings that the certificate is self-signed or that no timestamp is present are normal for this directly distributed app.

## Installing and upgrading

### First installation

1. On your Android phone, open [the latest Blank Screen release](https://github.com/PaulDaviesC/blank-screen/releases/latest).
2. Under **Assets**, download `blank-screen-v<version>-release.apk`. Do not download the `.aab` file or the source-code archives.
3. Open the downloaded APK. If Android asks, allow your browser or file manager to install unknown apps, then confirm the installation. You can turn that permission off again afterward.
4. Open **Blank Screen** and set it as the default Home app when prompted, or choose it in the system's default Home app settings.

Anyone who already has an earlier debug-signed or differently signed Blank Screen must uninstall it once before installing the first release-signed APK. Before uninstalling, switch to another Home app in the system settings and write down any Focus schedules you want to keep. Uninstalling resets local Focus schedules and also deletes favourites and other settings, because Blank Screen stores its data only on the device and disables Android backups. After installing the release APK, recreate the schedules and set Blank Screen as the default Home app again.

### Upgrading

To upgrade, download the newer APK from [the latest release](https://github.com/PaulDaviesC/blank-screen/releases/latest) and open it. Any later release signed with the same key installs in place over the existing app and keeps your schedules, favourites, and settings. **Do not uninstall the existing app to upgrade it** after this one-time transition.

If you have a computer with Android platform tools, you can also install or upgrade over USB with:

```bash
adb install -r blank-screen-v1.0.1-release.apk
```

### Debug builds alongside the release

The debug builds introduced in [pull request #4](https://github.com/PaulDaviesC/blank-screen/pull/4) use the separate application ID `com.blankscreen.debug` and the label **Blank Screen (Debug)**. They install side by side with the release app and keep their own data. Choose which one is the default Home app in the system's default Home app settings. Older debug builds used `com.blankscreen` and conflict with the release app. The release workflow never publishes debug builds.

### Obtainium

[Obtainium](https://github.com/ImranR98/Obtainium) is an Android app that tracks releases and notifies you when an update is available.

1. Install Obtainium from its official GitHub releases.
2. Open Obtainium, choose **Add App**, and enter `https://github.com/PaulDaviesC/blank-screen`.
3. Add the app and install Blank Screen. If prompted to choose among files, select the `.apk`.
4. Allow Obtainium to install unknown apps when Android asks.
5. When Obtainium shows an update, install it from Obtainium. It upgrades the existing release app in place.

## Troubleshooting

### Installation problems

- **App not installed or conflicting package (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`):** The installed copy may be signed with a different key, or the downloaded APK may have a lower `versionCode` than the installed app. Check the certificate and version before removing anything.
- **Earlier debug build:** Follow the one-time uninstall instructions above.
- **Another launcher opens on Home:** This is expected outside Focus Mode if **Home Launcher Outside Focus** is set in Blank Screen's settings. Otherwise, check the system's default Home app settings.

### Failed release workflow

Open the failed run under **Actions** → **Release Android app**, or use:

```bash
gh run list --repo PaulDaviesC/blank-screen --workflow release.yml
gh run view <run-id> --repo PaulDaviesC/blank-screen --log-failed
```

- **Unit tests failed:** Fix the tests or the app and push the fix to `main`.
- **Missing or invalid signing secret:** Restore the affected secret from your backup, then start a new run. The workflow does not publish a fallback build.
- **Certificate mismatch:** Do not change the expected fingerprint to make the build pass. Check that the secrets contain the original keystore and alias.
- **Package or version mismatch:** Check the application ID in `app/build.gradle.kts`. Published releases must use `com.blankscreen`, not `com.blankscreen.debug`.
- **Release already exists or partial release:** Check the GitHub Releases page. If publishing created an incomplete release or a tag without finishing, inspect it before removing anything, then start a new manual run for a fresh version.
- **No workflow run after a push:** Check that the push went to `main`. If every changed file is under `docs/` or is a Markdown file, skipping the release is expected. Use a manual run if you still want to publish.
- **Gradle or Java errors:** Use JDK 17 and the committed Gradle wrapper, which downloads Gradle 8.11.1. Check that `ANDROID_HOME` or `local.properties` points to the Android SDK.
- **Missing Android SDK packages:** Install them with `sdkmanager "platforms;android-35" "build-tools;35.0.0"`.
- **Local build produces an unsigned APK:** No complete signing configuration was found. Check the properties file path, its four fields, and the keystore path. Environment variables override Gradle properties, which override the properties file.
- **Incorrect keystore password:** Use the passwords from your secure backup. If using a properties file, check that special characters are escaped correctly.
- **Checksum mismatch:** Download the files again. Do not install a file whose checksum or signing certificate does not match.
- **Invalid version name:** Enter a version such as `1.1.0`, without a leading `v`, that is newer than all existing versions.
- **Publishing fails with a permission error:** Check **Settings** → **Actions** → **General** → **Workflow permissions**, and check whether repository rules prevent GitHub Actions from creating tags or releases.
- **Signing key exposed or lost:** If the key is exposed, secure the backup and investigate where it leaked. Do not generate a replacement key as a routine fix: Android users cannot upgrade to an app signed with a different key without removing the existing app. If a replacement is unavoidable, tell users to record their schedules and settings first.

For a transient failure, rerun the failed jobs or all jobs from the run page. The workflow checks existing releases again when it computes the version, so starting over after a published release would create a newer version.

## Changing the release process

Make changes to the workflow or signing configuration through a pull request and let CI run. When the change is merged into `main`, watch the resulting release run and verify the downloaded APK and AAB as described above. Update this document in the same pull request or in a separate documentation-only push.
