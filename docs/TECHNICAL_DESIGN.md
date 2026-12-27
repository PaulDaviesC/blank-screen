# Blank Screen — Technical Design

A lightweight, offline Android home screen launcher inspired by Minimalist Phone. Every app is represented purely as plain monochrome text — no logos, icons, badges, or widgets. During scheduled focus hours, the scrollable app list disappears completely so launching any app requires deliberately typing its name.

## 1. Overview & Scope

| Property | Specification |
| --- | --- |
| **Platform** | Android 8.0+ (API 26+) |
| **Stack** | Kotlin, Jetpack Compose, Material 3 (monochrome) |
| **Persistence** | Jetpack DataStore Preferences (local-only) |
| **Blocking & Timers** | Out of scope (handled by StayFree) |
| **Deliverable** | Complete Gradle project + installable debug APK |

**Zero-bloat boundary:** No app blocking, pause prompts, usage stats permissions, notifications, or internet access. All friction comes strictly from hiding visual cues and requiring intentional text search.

## 2. System Architecture

A single-activity Compose app keeps cold-start latency negligible and battery impact near zero. Installed launchable apps are queried via `PackageManager` without loading any icon drawables.

```mermaid
flowchart TD
    Home["Android HOME Intent (CATEGORY_HOME + DEFAULT)"] --> Activity["LauncherActivity (Single-activity Compose host)"]
    Activity -->|loads installed apps| Repo["AppRepository (PackageManager text labels only)"]
    Activity -->|checks mode| Engine{"ScheduleEngine (Local time vs saved schedules)"}
    Store["DataStore Preferences (Schedules, min chars, favourites)"] -->|schedules| Engine
    Engine -->|in focus window| Focus["Focus Mode UI (Search-only, zero list, zero icons)"]
    Engine -->|outside window| Normal["Normal Mode UI (Alphabetical text list + search)"]
```

## 3. Mode Behaviour & UI States

The launcher switches automatically between **Normal Mode** and **Focus Mode** based on active schedules (or a manual toggle in Settings).

| Area | Normal Mode | Focus Mode (Scheduled) |
| --- | --- | --- |
| **Home screen** | Time, date, text-only favourites list, always-visible Phone & Camera shortcuts, and link to app list | Time, date, subtle active-schedule label, always-visible Phone & Camera shortcuts, favourites (optional toggle), and a plain search input |
| **App list** | Alphabetical text-only list of installed apps (still no icons) | Completely hidden — no scrolling or browsing apps |
| **Search** | Instant substring filter over the alphabetical list | Results stay hidden until you type at least *N* characters (default 2), then show matching plain-text names only |
| **Visual style** | Matte black background, crisp white/grey typography, zero logos | Identical monochrome style with minimal on-screen elements |

### Always-Visible Default Shortcuts
- **Phone** (`Intent.ACTION_DIAL`) and **Camera** (`MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA`) sit at the bottom corners of the home screen in both Normal Mode and Focus Mode, just like Minimalist Phone.

### Home Screen Favourites
- Users can mark any installed app as a favourite so its plain-text name appears directly on the home screen.
- Settings includes an optional toggle to hide favourites during Focus Mode for maximum friction.

## 4. Focus Schedule Engine

Schedules are evaluated locally against the device clock whenever the home screen resumes and on each minute tick while visible (`ACTION_TIME_TICK`), avoiding heavy background services or alarm battery drain.

- **Multiple windows:** Support any number of recurring schedules, each with a name, active days of the week, start time, end time, and an enabled toggle (e.g. *Working Hours: Mon–Fri 09:00–18:00*).
- **Overnight wrap:** If `endMinutes < startMinutes` (e.g. `22:00–07:00`), the engine checks both the late-night segment on the current day and the early-morning carryover from the previous day.
- **Package updates:** A lightweight broadcast receiver listens for `PACKAGE_ADDED` and `PACKAGE_REMOVED` so newly installed apps appear without restarting the launcher.

## 5. Data Model & Manifest

### Kotlin Data Models

```kotlin
data class AppEntry(
    val packageName: String,
    val label: String // Plain text only — no Drawable/icon loaded
)

data class FocusSchedule(
    val id: String,
    val name: String,             // e.g. "Working Hours"
    val daysOfWeek: Set<Int>,     // Calendar.MONDAY .. Calendar.SUNDAY
    val startMinutes: Int,        // Minutes from midnight (e.g. 540 = 09:00)
    val endMinutes: Int,          // Minutes from midnight (e.g. 1080 = 18:00)
    val enabled: Boolean = true
)

data class LauncherSettings(
    val schedules: List<FocusSchedule> = emptyList(),
    val manualFocusOverride: Boolean = false,
    val minSearchCharsInFocus: Int = 2,
    val favoritePackages: List<String> = emptyList(),
    val hideFavoritesInFocusMode: Boolean = false
)
```

### Android Manifest Launcher Intent Filter

Declaring the `HOME` and `DEFAULT` categories registers the app with Android's Default Home App chooser, and Settings includes a direct shortcut to `Settings.ACTION_HOME_SETTINGS`.

```xml
<activity
    android:name=".MainActivity"
    android:exported="true"
    android:launchMode="singleTask"
    android:clearTaskOnLaunch="true"
    android:stateNotNeeded="true">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.HOME" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>
</activity>
```

## 6. Build Plan & Defaults to Confirm

1. **Project & Launcher Manifest:** Set up Kotlin + Compose Gradle project, `HOME` intent filter, and monochrome theme.
2. **App Repository & Dual-Mode UI:** Query launchable apps (labels only), build the Focus Mode search-only screen, Normal Mode alphabetical text list, Phone/Camera default shortcuts, and home screen Favourites.
3. **Schedule Engine & Settings:** Implement schedule evaluation with unit tests, DataStore persistence, schedule CRUD UI, and Default Home shortcut.
4. **Compile & Package APK:** Run unit tests and `./gradlew assembleDebug` to produce a verified, sideload-ready APK with installation instructions.

### Configurable Defaults
- **Minimum search characters in Focus Mode:** `2` characters (configurable in Settings).
- **Phone & Camera shortcuts:** Always visible at the bottom corners in both modes.
- **Favourites on home screen:** Visible by default, with an optional toggle to hide during Focus Mode.
- **Manual Focus Mode toggle:** Included in Settings for testing or ad-hoc focus sessions.
