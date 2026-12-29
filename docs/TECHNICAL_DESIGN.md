# Blank Screen — Technical Design

A lightweight, offline Android home screen launcher. Every app is plain monochrome text — no logos, icons, badges, or widgets. During scheduled focus hours, the scrollable app list disappears so launching any app requires deliberately typing its name.

Home handoff outside Focus Mode is specified in [FAST_HANDOFF_DESIGN.md](FAST_HANDOFF_DESIGN.md).

## 1. Overview & Scope

| Property | Specification |
| --- | --- |
| **Platform** | Android 8.0+ (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`) |
| **Stack** | Kotlin, Jetpack Compose, Material 3 (monochrome) |
| **Persistence** | Jetpack DataStore Preferences (local-only), with `kotlinx.serialization` JSON for lists |
| **App discovery** | `LauncherApps` for the current user (`Process.myUserHandle()`) |
| **Blocking & Timers** | Out of scope (handled by StayFree) |
| **Deliverable** | Complete Gradle project + installable APKs from GitHub Releases |

**Boundary:** No app blocking, pause prompts, usage stats, or `android.permission.INTERNET`. The only optional runtime permission is `POST_NOTIFICATIONS` on Android 13+, used for the Focus Mode notification. Friction comes from hiding visual cues and requiring intentional text search.

**User scope:** Query and launch apps for `Process.myUserHandle()` only.

## 2. System Architecture

A single-activity Compose app loads launchable activities through `LauncherApps.getActivityList(null, Process.myUserHandle())` as plain-text labels.

```mermaid
flowchart TD
    Home["HOME or LAUNCHER intent"] --> Activity["MainActivity"]
    Activity -->|CATEGORY_HOME and fallback selected and Focus off| Handoff["HomeRouter forwards to chosen launcher"]
    Activity -->|otherwise| UI["Blank Screen UI"]
    UI --> Repo["AppRepository"]
    UI --> Engine["ScheduleEngine"]
    Store["DataStore"] --> Engine
    Engine -->|Focus on| Focus["Focus Mode search"]
    Engine -->|Focus off| Normal["Normal Mode list"]
    Engine -->|Focus on| Note["FocusNotificationManager"]
```

`MainActivity` is `singleTask` and `excludeFromRecents`. App loading runs on `Dispatchers.IO` in `AppRepository`, which exposes `StateFlow<List<AppEntry>>`. `LauncherViewModel` exposes `StateFlow<LauncherUiState>`. Blank Screen's own package is filtered out.

## 3. Mode Behaviour & UI States

```
isFocusMode = manualFocusOverride || (!suppressed && activeSchedules.isNotEmpty())
```

Manual override forces Focus Mode on and clears any session suppression. If `suppressedUntilEpochMillis` is set and now is still before that instant, scheduled Focus Mode stays off until the current session ends. The next scheduled window then activates normally.

| Area | Normal Mode | Focus Mode |
| --- | --- | --- |
| **Home** | Clock, date, favourites, Phone & Camera, Settings, Apps link | Clock, date, active-schedule label, Phone & Camera, optional favourites, Settings, search |
| **App list** | Alphabetical text list | Hidden |
| **Search** | Instant substring filter | Results hidden until 2 normalized characters |
| **Visual style** | Matte black, white/grey type, zero logos | Same |

Search is case- and Latin-diacritic-insensitive via `Normalizer.Form.NFD`. Combining-mark-only queries do not reveal the Focus Mode list. The 2-character threshold is fixed and is not configurable in Settings.

**Active-schedule label:** first matching schedule name in settings-list order, or `Manual Focus` when only the manual override is on.

### Launcher Lifecycle & Layout
- `onNewIntent` resets navigation to Home, clears search, and hides the IME.
- `BackHandler`: Settings and App List return to Home; Back on Home is consumed.
- Edge-to-edge dark system bars; content uses `safeDrawingPadding()`, `navigationBarsPadding()`, and `imePadding()`.
- Search is cleared on app launch, `onStop` (except configuration changes), and `onNewIntent`.

### Smart Launcher Handoff
- Settings has an explicit **Home Launcher Outside Focus** picker. Default is `null` (no handoff).
- `FallbackLauncherResolver` lists `ACTION_MAIN` + `CATEGORY_HOME` activities, excluding Blank Screen and `FallbackHome` stubs.
- `HomeRouter.decide(...)` forwards only when Focus Mode is off, the intent is `CATEGORY_HOME`, a fallback component is selected, the first-launch role prompt is not pending, and the component is not Blank Screen itself.
- Outside Focus Mode, Home uses a synchronous fast path: `HandoffCache` reads a SharedPreferences mirror of schedules, pause state, and the pre-resolved fallback component, then `MainActivity` starts that launcher before Compose or DataStore work. Details are in [FAST_HANDOFF_DESIGN.md](FAST_HANDOFF_DESIGN.md).
- The `HOME` intent filter stays enabled. Disabling a Home alias would re-prompt for the default launcher whenever Focus Mode starts, ends, or is paused.
- `CATEGORY_LAUNCHER` opens always show Blank Screen.
- If the saved launcher is missing or launch fails, Blank Screen stays visible. A confirmed uninstall clears the saved choice.

### Default Home prompt
- On Android 10+, the first launch claims `has_prompted_default_home` atomically and requests `RoleManager.ROLE_HOME` through `startActivityForResult`.
- Settings **Set as Default Launcher** uses the same `homeRoleLauncher`. If the role is already held, unavailable, or the request returns without granting, the app opens `Settings.ACTION_HOME_SETTINGS`.
- API 26–28 skip `RoleManager` and open Home settings.

### Phone, Camera, Favourites
- Phone uses `ACTION_DIAL`. Camera prefers `STILL_IMAGE_CAMERA` and falls back to `ACTION_IMAGE_CAPTURE`.
- Favourites are flattened `ComponentName`s. Temporarily unavailable apps stay stored and are hidden from Home. Reorder swaps with the next visible favourite.

### Settings & Schedule Editor
- Monochrome cards, sticky headers, whole-row switches, and native time pickers.
- Schedule editor lists Monday–Sunday. Each enabled day has Start/End pills and **Copy to all on**.

## 4. Focus Schedule Engine

`ScheduleEngine` uses an injected `Clock`. A default `SystemZoneClock` reads `ZoneId.systemDefault()` on every call.

- **Per-day windows:** `FocusSchedule.dayWindows: Map<DayOfWeek, TimeWindow>`.
- **Same-day window** (`start < end`): active on that day in `[start, end)`.
- **Overnight window** (`start > end`): active on the start day if `now >= start`, and on the next day if `now < end` via `dayWindows[today.minus(1)]`.
- **Validation:** at least one day; every enabled day has `start != end` and times in `0..1439`. Blank names save as `"Focus"`.
- **`currentSessionEnd(schedules, now)`:** latest end `Instant` among currently active windows, including overnight windows that end the next morning.
- **Legacy JSON:** if stored JSON has `daysOfWeek` + `startMinutes` + `endMinutes` and no `dayWindows`, decode migrates those hours onto each listed day.

Time broadcasts (`TIME_TICK`, `TIME_CHANGED`, `TIMEZONE_CHANGED`, `DATE_CHANGED`, `LOCALE_CHANGED`) re-evaluate while resumed.

## 5. Session suppression & notification

- DataStore key `suppressed_until_epoch_millis`.
- **Turn off for this session** sets suppression to `currentSessionEnd` and clears manual override.
- **Resume Focus** clears suppression.
- Adding, editing, toggling, or deleting a schedule clears suppression.
- `FocusNotificationManager` posts a silent ongoing notification on channel `focus_mode_active` (`IMPORTANCE_LOW`) when Blank Screen is active in Focus Mode and notifications are allowed.
- Title: `Focus Mode active`. Text: `Manual Focus Mode` when the manual override is on, otherwise `Active until <time>`.
- Scheduled notifications use `setTimeoutAfter` so they expire at `sessionEnd` even if Blank Screen is backgrounded. Manual Focus notifications do not time out.
- The notification is not posted from a background service and does not wake the device when a schedule starts while the user is in another app.
- Action **Turn off for this session** is handled by non-exported `FocusNotificationActionReceiver`.
- Android 13+ requests `POST_NOTIFICATIONS` once. Denial does not crash or nag. Settings can open the system notification screen if the permission was permanently denied.

## 6. Data Model, Persistence & Manifest

```kotlin
data class TimeWindow(val startMinutes: Int, val endMinutes: Int)

data class FocusSchedule(
    val id: String,
    val name: String,
    val dayWindows: Map<DayOfWeek, TimeWindow>,
    val enabled: Boolean = true,
)

data class LauncherSettings(
    val schedules: List<FocusSchedule> = emptyList(),
    val manualFocusOverride: Boolean = false,
    val favoriteComponents: List<String> = emptyList(),
    val hideFavoritesInFocusMode: Boolean = false,
    val hasPromptedDefaultHome: Boolean = false,
    val fallbackLauncherComponent: String? = null,
    val suppressedUntilEpochMillis: Long? = null,
    val hasPromptedNotifications: Boolean = false,
)
```

Focus Mode search always uses the constant `2`. A legacy `min_search_chars_in_focus` preference is ignored.

DataStore keys include `schedules_json`, `favorites_json`, `manual_focus_override`, `hide_favorites_in_focus_mode`, `has_prompted_default_home`, `fallback_launcher_component`, `suppressed_until_epoch_millis`, and `has_prompted_notifications`. Decode uses `ignoreUnknownKeys = true` and falls back to empty lists.

Home routing also keeps a synchronous `blank_screen_handoff` SharedPreferences mirror of the Focus inputs and resolved fallback component. DataStore remains authoritative; every settings edit write-through updates the mirror.

`<queries>` covers `CATEGORY_LAUNCHER`, `CATEGORY_HOME`, `ACTION_DIAL`, `STILL_IMAGE_CAMERA`, and `IMAGE_CAPTURE`.

The adaptive launcher icon uses 108dp vector foreground and background layers, plus solid-black `ic_launcher.png` fallbacks from mdpi through xxxhdpi.

## 7. Release & Distribution Pipeline

Signed APKs and Android App Bundles for `com.blankscreen` are published on [GitHub Releases](https://github.com/PaulDaviesC/blank-screen/releases/latest). Every push or merge to `main` starts `.github/workflows/release.yml`, except pushes that only change documentation (`docs/**` and `**/*.md`). The **Release Android app** workflow can also be run manually on `main`, with an optional custom version name.

The workflow checks for the four signing secrets, runs JVM unit tests, and derives versions from the workflow run number. The first release is `versionName` `1.0.1` with `versionCode` `2`; subsequent releases increase both values. `RELEASE_VERSION_NAME` and `RELEASE_VERSION_CODE` pass these values to Gradle.

Release builds enable R8 minification and resource shrinking. Signing credentials come from `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD`, or from the matching `blankscreen.*` Gradle properties, or from a local `keystore.properties` file, in that order. The same keystore therefore works on a laptop and in GitHub Actions.

If any of the four GitHub secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`) is missing, the workflow fails. There is no debug fallback. Before publishing, the workflow verifies the APK and AAB signatures against the expected certificate fingerprint and checks the APK's package and version. Each release attaches `blank-screen-<tag>-release.apk`, `blank-screen-<tag>-release.aab`, and `SHA256SUMS.txt`.

GitHub Actions secrets are write-only and are not a backup. Keep a separate backup of the `.jks` file and passwords. `.jks`, `.keystore`, and `keystore.properties` files are gitignored.

Pull requests and pushes to `main` run `.github/workflows/ci.yml` (`testDebugUnitTest` and `assembleDebug`) without release signing secrets.

See [release-process.md](release-process.md) for the complete documentation.

## 8. Defaults
- Focus Mode search minimum: fixed `2`
- Phone & Camera: visible when a handler resolves
- Favourites: visible by default, optional hide in Focus Mode
- Manual Focus: forces Focus Mode on
- Schedule names: empty saves as `"Focus"`
- Handoff: none until the user picks a launcher
- Session suppression: none until the user turns Focus off for the session
