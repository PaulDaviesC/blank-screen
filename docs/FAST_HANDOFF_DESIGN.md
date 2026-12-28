# Fast launcher handoff

When Focus Mode is inactive and a fallback Home app is selected, pressing Home should open that launcher immediately. This note records the lag found in the previous handoff path, the in-app fast path that replaces it, and the cases that still use the slower DataStore route.

See also [TECHNICAL_DESIGN.md](TECHNICAL_DESIGN.md).

## Root causes in the previous implementation

`MainActivity` is the default `HOME` activity. Outside Focus Mode it forwarded to the user-selected launcher, but the critical path did extra work before `startActivity`:

1. **Compose and window setup ran first.** Cold start always called `enableEdgeToEdge()` and `setContent { ... }` before routing. Inflating the launcher UI delayed the handoff even when Blank Screen was about to finish.
2. **Routing waited on DataStore.** `handleLaunch()` launched a coroutine and suspended on `settingsRepository.settings.first()`. Home therefore waited for an asynchronous disk read on every press, including `onNewIntent` and `onResume`.
3. **`PackageManager.queryIntentActivities` ran on the critical path.** `validatedFallback()` queried every `CATEGORY_HOME` activity and loaded labels before deciding to forward.
4. **Handoff animations were not suppressed.** The fallback intent used only `FLAG_ACTIVITY_NEW_TASK`. There was no `FLAG_ACTIVITY_NO_ANIMATION`, `ActivityOptions.makeCustomAnimation(..., 0, 0)`, `overrideActivityTransition` on API 34+, or `overridePendingTransition(0, 0)` on older APIs. The activity theme also kept the default window animation.
5. **Focus state was not available synchronously.** The only in-memory copy was `cachedSettings`, filled after the first DataStore emission. A process restart or a Home press that arrived before that emission fell back to the slow path.

The previous theme already used an opaque black `windowBackground`. It did **not** use `Theme.NoDisplay`, which can stall activity starts for seconds. Handoff also stayed inside `MainActivity`; there was no background service or receiver that would start the other launcher after Home, so Android's post-Home `stopAppSwitches` delay was not the main lag source.

## Chosen design: in-app fast path

Blank Screen remains the default Home app. The `HOME` / `LAUNCHER` intent filter stays enabled at all times.

Disabling a `HOME` component alias while Focus Mode is off would make the system launch the other launcher directly, but changing enabled Home components causes Android to treat the default Home app as changed and re-prompt. Schedule start/end and **Turn off for this session** would toggle that alias often. The fast path keeps the alias stable and forwards from `MainActivity` instead.

### Synchronous handoff cache

`HandoffCache` keeps a process-local snapshot and a `SharedPreferences` mirror (`blank_screen_handoff`) of the inputs needed to route Home:

- decoded focus schedules
- `manualFocusOverride`
- `suppressedUntilEpochMillis`
- configured fallback component
- pre-resolved fallback `ComponentName`
- last known fallback availability
- `hasPromptedDefaultHome`

The cache stores schedule inputs, not a frozen `isFocusMode` boolean. Each Home press evaluates `ScheduleEngine` with the current clock, so schedule start/end and pause expiry stay correct without waiting for `TIME_TICK`.

DataStore remains the source of truth. `SettingsRepository` write-through updates the mirror in the same edit that persists settings, including notification **Turn off for this session**. `HandoffCache` serializes snapshot reads, writes, availability marks, and clears so a background validation cannot overwrite a newer Focus or pause value. SharedPreferences writes use `apply()` to avoid blocking the main thread. `BlankScreenApp` collects DataStore on process start, hydrates the mirror, and checks the target with `PackageManager.resolveActivity` for `ACTION_MAIN` + `CATEGORY_HOME` inside the same `collectLatest` block, so a newer settings emission cancels a stale validation.

If the mirror has never been written (first launch after install or upgrade), routing uses the previous DataStore path once, then fills the cache. Corrupt `schedules_json` in the mirror is treated as unresolved so routing falls back to DataStore instead of assuming there are no schedules.

### Critical path

On a `CATEGORY_HOME` intent, `MainActivity` reads the cache before Compose setup:

1. If the cache is unresolved, or the Android 10+ default-Home prompt has not been claimed, use the slow path.
2. Evaluate Focus Mode from cached schedules, override, pause, and the current clock.
3. Ask `HomeRouter` whether to stay or forward.
4. If forwarding, start the cached component immediately, suppress animations, and `finish()`. Skip `setContent` on a cold handoff.
5. If staying, show Blank Screen without waiting for DataStore to make the stay/forward decision. A Focus-mode stay keeps the launcher UI visible even when a fallback is configured; cold Home starts must not hide that UI.

`PackageManager.queryIntentActivities` remains on the slow path and in Settings. The fast path uses the pre-resolved component. If `startActivity` fails, or the slow path finds the saved component missing, Blank Screen marks the target unavailable and falls back to the UI.

### Transitions

The fallback intent adds `FLAG_ACTIVITY_NO_ANIMATION` and `FLAG_ACTIVITY_RESET_TASK_IF_NEEDED`, and starts with `ActivityOptions.makeCustomAnimation(context, 0, 0)`. API 34+ calls `overrideActivityTransition` for open and close; older APIs call `overridePendingTransition(0, 0)` after `startActivity` and again after `finish()`. The activity theme uses a zero-animation `windowAnimationStyle`. The window stays opaque black.

## Why this stays consistent

| Event | Cache behaviour |
| --- | --- |
| Settings write | DataStore edit, then immediate mirror write |
| Process start | SharedPreferences loaded into memory; DataStore collect refreshes the mirror |
| Schedule boundary | Re-evaluated from cached windows and the current clock |
| Session pause / resume | `suppressedUntilEpochMillis` mirrored on write; expiry compared with now |
| Fallback changed | Resolved component replaced; availability reset to true until proven otherwise |
| Fallback activity missing | Background `resolveActivity` for `CATEGORY_HOME`, a slow-path miss, or a failed `startActivity` marks it unavailable |
| Fallback package uninstalled | Existing ViewModel uninstall handling still clears the DataStore choice, which write-through clears in the mirror |

## Edge cases

- **Cold start vs `onNewIntent`:** both read the cache first. Cold handoff skips Compose. Warm Home presses reuse the same decision and still reset navigation when Blank Screen stays visible.
- **Schedule start/end:** windows remain half-open. At the start minute Focus turns on and Home stays in Blank Screen. At the end minute Focus turns off and Home forwards again.
- **Overnight windows:** early-morning evaluation still uses the previous day's overnight window.
- **Session pause expiry:** while `now < suppressedUntil`, scheduled Focus stays off and Home forwards. At expiry, Focus returns if the window is still active.
- **Pause that ends with the session:** if suppression lasts until the schedule end, Focus does not turn back on at that instant because the window has already ended.
- **Manual Focus:** override still outranks pause and always stays in Blank Screen.
- **Target uninstalled or component changed:** a failed launch shows Blank Screen. A later Settings query or uninstall cleanup can clear or replace the saved component.
- **`CATEGORY_LAUNCHER`:** opening Blank Screen from another launcher's app list still shows Blank Screen.
- **First-launch Home prompt:** Android 10+ still uses the slow path until `hasPromptedDefaultHome` is claimed, so the role prompt is not skipped. If the Home role is already held, or `ROLE_HOME` is unavailable, the slow path records `hasPromptedDefaultHome` without showing the prompt so later Home presses can use the fast path.
- **Focus cold start with a fallback configured:** after a previous handoff `finish()`, the next Home press during Focus Mode cold-starts `MainActivity`. The stay decision keeps Blank Screen visible instead of leaving an empty black window.
- **Corrupt handoff schedules:** unparseable mirrored `schedules_json` makes the cache unresolved and falls back to DataStore.
- **Android 14+ vs older transitions:** API 34+ uses `overrideActivityTransition`; API 26–33 uses `overridePendingTransition`, including after `finish()`.
- **Configuration change:** a restored activity does not immediately re-handoff from `onCreate`, matching the previous restore behaviour.

## Verification

JVM tests cover cache round-trips, DataStore write-through, cache thread-safety, corrupt schedule mirrors, the Focus stay UI rule, schedule boundaries, overnight windows, pause expiry, missing or self-package fallbacks, unresolved cache, and the first-launch prompt gate, including the already-held Home role case.

```bash
./gradlew testDebugUnitTest assembleDebug
```

On a device:

1. Set Blank Screen as the default Home app and pick another launcher under **Home Launcher Outside Focus**.
2. Leave Focus Mode, then press Home from another app. The other launcher should appear without a Blank Screen flash or a second animation.
3. Repeat during an active schedule: Home should stay on Blank Screen.
4. Use **Turn off for this session**, press Home, and confirm the other launcher opens. After the session ends, the next scheduled window should keep Blank Screen on Home.
5. Open Blank Screen from the other launcher's app list and confirm Settings is still reachable.
6. Uninstall or change the fallback launcher and confirm Home falls back to Blank Screen instead of crashing.
