# Blank Screen — Technical Design

A lightweight, offline Android home screen launcher inspired by Minimalist Phone. Every app is represented purely as plain monochrome text — no logos, icons, badges, or widgets. During scheduled focus hours, the scrollable app list disappears completely so launching any app requires deliberately typing its name.

## 1. Overview & Scope

| Property | Specification |
| --- | --- |
| **Platform** | Android 8.0+ (`minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`) |
| **Stack** | Kotlin, Jetpack Compose, Material 3 (monochrome) |
| **Persistence** | Jetpack DataStore Preferences (local-only), with `kotlinx.serialization` JSON for lists |
| **App discovery** | `LauncherApps` for the current user (`Process.myUserHandle()`) |
| **Blocking & Timers** | Out of scope (handled by StayFree) |
| **Deliverable** | Complete Gradle project + installable debug APK |

**Zero-bloat boundary:** No app blocking, pause prompts, usage stats, notifications, runtime or dangerous permissions, or `android.permission.INTERNET`. All friction comes strictly from hiding visual cues and requiring intentional text search.

**v1 user scope:** Query and launch apps for `Process.myUserHandle()` only. Work Profile / Private Space support can be added later via `UserManager.userProfiles` and a `userSerialNumber` on `AppEntry`.

## 2. System Architecture

A single-activity Compose app keeps cold-start latency negligible and battery impact near zero. Launchable activities are loaded through `getSystemService(LauncherApps::class.java).getActivityList(null, Process.myUserHandle())` as plain-text labels — no icon drawables.

```mermaid
flowchart TD
    Home["Android HOME Intent (CATEGORY_HOME + DEFAULT + LAUNCHER)"] --> Activity["MainActivity (Single-activity Compose host)"]
    Activity -->|loads launchable activities| Repo["AppRepository (LauncherApps text labels only)"]
    Activity -->|checks mode| Engine{"ScheduleEngine (java.time.Clock vs saved schedules)"}
    Store["DataStore Preferences (JSON schedules, min chars, favourites)"] -->|schedules| Engine
    Engine -->|in focus window or manual override| Focus["Focus Mode UI (Search-only, zero list, zero icons)"]
    Engine -->|outside window| Normal["Normal Mode UI (Alphabetical text list + search)"]
    Callback["LauncherApps.Callback"] -->|package add/remove/change| Repo
```

App loading and alphabetical sorting run on `Dispatchers.IO` inside a `ViewModel` that exposes `StateFlow<List<AppEntry>>`. The in-memory list refreshes only when a `LauncherApps.Callback` fires (`onPackageAdded`, `onPackageRemoved`, `onPackageChanged`, `onPackagesAvailable`, `onPackagesUnavailable`). Blank Screen's own `packageName` is filtered out of the app list and the favourites picker.

## 3. Mode Behaviour & UI States

The launcher switches automatically between **Normal Mode** and **Focus Mode**:

`isFocusMode = manualFocusOverride || activeSchedules.isNotEmpty()`

A manual override forces Focus Mode on. It never bypasses an active schedule.

| Area | Normal Mode | Focus Mode |
| --- | --- | --- |
| **Home screen** | Clock, date, text-only favourites, always-visible Phone & Camera shortcuts, plain-text **Settings** trigger, and a link to the app list | Clock, date, subtle active-schedule label, always-visible Phone & Camera shortcuts, favourites (optional toggle), plain-text **Settings** trigger, and a plain search input |
| **App list** | Alphabetical text-only list of installed launchable activities (still no icons) | Completely hidden — no scrolling or browsing apps |
| **Search** | Instant substring filter over the alphabetical list, case- and diacritic-insensitive via `Normalizer.Form.NFD` | Results stay hidden until `query.trim().length >= minSearchCharsInFocus` (default 2), then show matching plain-text names only, using the same NFD match |
| **Visual style** | Matte black background, crisp white/grey typography, zero logos | Identical monochrome style with minimal on-screen elements |

The home clock and date respect `DateFormat.is24HourFormat(context)` and the device locale, and refresh on the same time broadcasts as the schedule engine.

**Active-schedule label:** When one or more schedules are active, show the first matching schedule name in settings-list order. When Focus Mode is on only because of the manual override, show `Manual Focus`.

### Launcher Lifecycle & Layout
- `MainActivity` is `singleTask`. `onNewIntent` resets navigation to Home, clears the search query, and hides the IME.
- Compose `BackHandler`: Settings and App List return to Home; Back on Home is consumed and does not `finish()` the launcher.
- `enableEdgeToEdge()` uses a dark system-bar style. Home content applies `safeDrawingPadding()`, `navigationBarsPadding()`, and `imePadding()` so the clock, search field, and Phone/Camera corners stay clear of system bars and the keyboard on Android 15+.
- Search query is cleared and the IME dismissed on app launch, `onStop`, and `onNewIntent`, so returning Home never leaves a previous Focus Mode result ready to tap.

### Always-Visible Default Shortcuts
- **Phone** (`Intent.ACTION_DIAL`) and **Camera** (`MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA`) sit at the bottom corners of the home screen in both modes.
- Shortcuts launch through a safe helper that adds `FLAG_ACTIVITY_NEW_TASK` and catches `ActivityNotFoundException`.
- If `INTENT_ACTION_STILL_IMAGE_CAMERA` does not resolve, Camera falls back to `MediaStore.ACTION_IMAGE_CAPTURE`. If neither resolves, the shortcut is hidden. Phone is hidden the same way if no dialer resolves.
- `ACTION_DIAL` opens the dialer UI and requires no runtime `CALL_PHONE` permission.

### Home Screen Favourites
- Favourites are keyed by flattened `ComponentName` and resolved against the live `AppEntry` list. Missing or uninstalled entries are omitted from the home screen and pruned from storage.
- Pin or unpin by long-pressing an app in the Normal Mode app list, or from a Favourites manager in Settings.
- The home favourites list scrolls inside a bounded middle region so the Phone and Camera corners stay anchored.
- Settings includes an optional toggle to hide favourites during Focus Mode.

### Settings Entry
- A subtle plain-text monochrome **Settings** label on the home screen opens Settings. Long-press on the clock/date is an equivalent zero-icon path. No icon buttons.

## 4. Focus Schedule Engine

`ScheduleEngine` takes an injected `java.time.Clock` so unit tests can freeze time. Schedules are evaluated locally whenever Home resumes and while it is visible. There is no background service or alarm.

While the activity is resumed, register dynamically for `ACTION_TIME_TICK`, `ACTION_TIME_CHANGED`, `ACTION_TIMEZONE_CHANGED`, and `ACTION_DATE_CHANGED`. Unregister in `onPause`. Re-evaluate immediately in `onResume`.

- **Multiple windows:** Any number of recurring schedules, each with a name, `Set<DayOfWeek>`, start time, end time, and enabled toggle (e.g. *Working Hours: Mon–Fri 09:00–18:00*).
- **Day type:** `java.time.DayOfWeek` (`MONDAY` = 1 … `SUNDAY` = 7), available natively on API 26+.
- **Window semantics:** Half-open `[startMinutes, endMinutes)`. A schedule is active at `startMinutes` and inactive at `endMinutes`.
- **Overnight wrap:** If `endMinutes < startMinutes` (e.g. `22:00–07:00`), the late-night segment matches when today is in `daysOfWeek` and `nowMinutes >= startMinutes`. The early-morning carryover matches when `now.dayOfWeek.minus(1)` is in `daysOfWeek` and `nowMinutes < endMinutes`.
- **Validation:** Reject empty `daysOfWeek` and `startMinutes == endMinutes`. A blank name is saved as `"Focus"`.
- **Package updates:** `LauncherApps.Callback` replaces a package `BroadcastReceiver`. Android 8+ does not deliver implicit package broadcasts to manifest-registered receivers, and `LauncherApps` already reports installs, uninstalls, renames, and enable/disable changes.

## 5. Data Model, Persistence & Manifest

### Kotlin Data Models

```kotlin
data class AppEntry(
    val componentName: String, // Flattened ComponentName, e.g. "com.example/.MainActivity"
    val packageName: String,
    val label: String          // Plain text only — no Drawable/icon loaded
)

data class FocusSchedule(
    val id: String,
    val name: String,                    // e.g. "Working Hours"; blank saves as "Focus"
    val daysOfWeek: Set<DayOfWeek>,      // java.time.DayOfWeek; at least one day required
    val startMinutes: Int,               // Minutes from midnight (e.g. 540 = 09:00)
    val endMinutes: Int,                 // Minutes from midnight (e.g. 1080 = 18:00)
    val enabled: Boolean = true
)

data class LauncherSettings(
    val schedules: List<FocusSchedule> = emptyList(),
    val manualFocusOverride: Boolean = false,
    val minSearchCharsInFocus: Int = 2,  // Clamped to 1..5
    val favoriteComponents: List<String> = emptyList(), // Ordered flattened ComponentNames
    val hideFavoritesInFocusMode: Boolean = false
)
```

Launches use `launcherApps.startMainActivity(componentName, Process.myUserHandle(), null, null)` so multi-activity apps open the exact activity the user picked.

### DataStore Serialization

Preferences DataStore stores primitives and unordered `Set<String>` only. Schedules and ordered favourites are serialized with `kotlinx.serialization`:

- `stringPreferencesKey("schedules_json")` holds `List<FocusSchedule>`
- `stringPreferencesKey("favorites_json")` holds ordered `favoriteComponents`

Decode with `ignoreUnknownKeys = true`. A `try/catch` around decode falls back to `emptyList()` so corrupt data cannot crash-loop the home screen. Scalar settings (`manualFocusOverride`, `minSearchCharsInFocus`, `hideFavoritesInFocusMode`) stay as native preference keys. `minSearchCharsInFocus` is clamped to `1..5` on read and write.

### Android Manifest

`<queries>` declares the intents Blank Screen must resolve on Android 11+ without `QUERY_ALL_PACKAGES`. `CATEGORY_LAUNCHER` lets a sideloaded install open from the current launcher so the user can reach the `Settings.ACTION_HOME_SETTINGS` shortcut. `excludeFromRecents` keeps Blank Screen out of the Recents carousel. The app still filters its own `packageName` out of its app list.

```xml
<queries>
    <intent>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent>
    <intent>
        <action android:name="android.intent.action.DIAL" />
    </intent>
    <intent>
        <action android:name="android.media.action.STILL_IMAGE_CAMERA" />
    </intent>
    <intent>
        <action android:name="android.media.action.IMAGE_CAPTURE" />
    </intent>
</queries>

<activity
    android:name=".MainActivity"
    android:exported="true"
    android:launchMode="singleTask"
    android:clearTaskOnLaunch="true"
    android:stateNotNeeded="true"
    android:excludeFromRecents="true">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.HOME" />
        <category android:name="android.intent.category.DEFAULT" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
</activity>
```

`AndroidManifest.xml` declares zero runtime or dangerous permissions and omits `android.permission.INTERNET`.

## 6. Build Plan & Defaults to Confirm

1. **Project & Launcher Manifest:** Kotlin + Compose Gradle project with `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35`, `<queries>`, the `HOME`/`DEFAULT`/`LAUNCHER` intent filter, `excludeFromRecents`, edge-to-edge, and the monochrome theme. No permissions.
2. **App Repository & Dual-Mode UI:** Load launchable activities through `LauncherApps` on `Dispatchers.IO`, self-filter Blank Screen, key entries by flattened `ComponentName`, and build Focus Mode search, the Normal Mode alphabetical list, safe Phone/Camera shortcuts, favourites, and the plain-text Settings trigger.
3. **Schedule Engine & Settings:** Implement `java.time` schedule evaluation with an injected `Clock` and unit tests, JSON DataStore persistence, schedule CRUD with validation, favourites management, and the Default Home shortcut.
4. **Compile & Package APK:** Run unit tests and `./gradlew assembleDebug` to produce a verified, sideload-ready APK with installation instructions.

### Configurable Defaults
- **Minimum search characters in Focus Mode:** `2`, clamped to `1..5` in Settings. Matching uses `query.trim()`.
- **Phone & Camera shortcuts:** Always visible at the bottom corners in both modes when a handler resolves.
- **Favourites on home screen:** Visible by default, with an optional toggle to hide during Focus Mode.
- **Manual Focus Mode toggle:** Included in Settings. It forces Focus Mode on and does not disable an active schedule.
- **Schedule names:** Empty names default to `"Focus"`.
