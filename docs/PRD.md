# Blank Screen — Product Requirements

Blank Screen is a minimalist Android home screen. Every app is plain text. There are no logos, icons, badges, or widgets. The product creates friction by hiding visual cues, not by blocking apps.

## Problem and philosophy

Most launchers compete for attention with icons, badges, and dense grids. Blank Screen does the opposite: a black screen, a clock, and deliberate text. App blocking, pause timers, and usage limits are out of scope. People who want blocking can keep using StayFree or a similar tool alongside this launcher.

## Core features

### Normal Mode
Outside focus hours, Home shows the clock, date, pinned favourites, Phone and Camera shortcuts, and a path to an alphabetical plain-text app list. Search filters that list immediately.

### Focus Mode
During a scheduled window, or when Manual Focus is on, the browsable app list disappears. Opening an app requires typing its name. Search results stay hidden until the query has at least **2** normalized characters. Matching ignores case and Latin diacritics.

### Per-day weekly schedules
A schedule can enable Monday through Sunday independently. Each enabled day has its own start and end time, chosen with the native time picker. **Copy to all on** copies one day's hours to every enabled day. Any number of schedules can exist. Overnight windows wrap past midnight.

### Temporary session exit
While Focus Mode is active, the user can turn it off for the rest of the current session from a persistent notification or from Settings. The next scheduled session still starts automatically. Settings can resume Focus during a paused window. Turning Manual Focus on clears a pause.

### Smart Launcher Handoff
In Settings, the user can pick another installed Home launcher, or **None (use Blank Screen)**. When Focus Mode is off and a fallback launcher is selected, pressing Home opens that launcher. Opening Blank Screen from the other launcher's app drawer always shows Blank Screen, so Settings stays reachable.

### First-launch default Home prompt
On Android 10+, the first launch asks once to make Blank Screen the default Home app. Cancelling does not nag again. Settings can request the role later, and falls back to system Home settings when needed.

### Phone, Camera, and favourites
Phone and Camera stay as plain-text shortcuts at the bottom corners when a handler exists. Favourites can be pinned from the Normal Mode list or Settings, reordered, and optionally hidden during Focus Mode.

## Non-goals

- App blocking, pause prompts, usage stats, or accessibility services
- Work Profile / Private Space in the current release
- Cloud sync, accounts, or network features
- Icon packs, widgets, or visual themes beyond monochrome dark

## Privacy and offline guarantee

Blank Screen does not declare `android.permission.INTERNET`. Settings live in local Preferences DataStore. Backup is disabled. The only optional runtime permission is `POST_NOTIFICATIONS` on Android 13+, used solely for the Focus Mode notification. If that permission is denied, the launcher still works; the notification is simply omitted.
