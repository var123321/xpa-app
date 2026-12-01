# Onboarding & the in-app tour

Two halves of one first run:

1. **`OnboardingActivity`** — a fullscreen WebView showing `assets/onboarding.html`.
   Four screens: Welcome → Start page (group picker) → Protection (switches + search
   engine) → Default browser.
2. **The coach-mark tour** (`apex.browser.ui.ios.tour`) — the first time the browser
   itself opens, `WebBrowserActivity` dims it and points at the three controls that are
   not discoverable: the address pill, the tabs button, the menu bolt.

The split is deliberate. A setup page can explain what Apex *is*; it cannot teach a
toolbar the user has never seen. So the "how it works" content lives in the tour, in
place, and onboarding stays about choices.

## What onboarding sends back

`window.Android.onboardingComplete(groupsJson, ads, proxy, theme, dismissed, ads, engineId)`

| argument | goes to |
|---|---|
| `groupsJson` | `SpeedDialPersistence.savePendingGroups()` — consumed once, when the home screen's library is first created (`HomeScreen.kt`). Falls back to `STARTER_GROUP_IDS` if nothing was kept. |
| `ads` (shield string + bool) | `userPreferences.adBlockEnabled` |
| `proxy` | `userPreferences.homepageSecureProxy` |
| `theme` | `userPreferences.homepageZineTheme` / `useTheme` |
| `dismissed` | recorded on the completion log only — skipping still counts as done |
| `engineId` | matched against `DEFAULT_SEARCH_ENGINES` → `searchChoice` + `searchUrl` |

Two more bridge methods feed the last screen:

- `Android.isDefaultBrowser()` → `"true"` / `"false"`. Checked on `show(4)` and again on
  `visibilitychange`, so returning from the OS setting flips the screen to
  "Apex is your default." without a reload.
- `Android.openDefaultBrowserSettings()` — `RoleManager.ROLE_BROWSER` on Android 10+,
  else `ACTION_MANAGE_DEFAULT_APPS_SETTINGS`, else `ACTION_SETTINGS`.

## The group catalogue

`INITIAL_GROUPS` in `HomeScreen.kt` holds fifteen groups: the five that seed a new
install (`STARTER_GROUP_IDS`) and ten more the picker offers switched off. Their ids are
the contract with the `GROUPS` table in `onboarding.html` — change one, change both.
Site icons in the picker are inlined as base64 data URIs so a first launch with no
network still shows real marks.

## The tour

- **Anchors, not lookups.** The bottom bar is Compose, so the tour cannot find its
  targets as Views. `BottomToolbar` reports each control's window bounds to
  `TourAnchors` (mutable Compose state) via `onGloballyPositioned`; the overlay reads
  them back and translates into its own origin. Rotation, the bar collapsing on scroll
  and phone vs TV all just work.
- **The hole is real.** The overlay draws the scrim, punches the highlight with
  `BlendMode.Clear` on an offscreen layer, and strokes a 2dp accent ring around it.
- **Input.** Tap anywhere outside the card advances; `Next` / `Got it` are focusable so a
  remote works; Back dismisses. If the bar has not laid out yet the card still shows,
  only without the hole.
- **Shown once.** `userPreferences.quickTourShown` defaults to **true** so existing
  installs are never surprised; onboarding clears it, and Settings → General → "Show the
  tour again" clears it too (then finishes Settings; the browser's `onResume` picks it
  up). The flag is set when the tour *starts*, so killing the app mid-tour does not
  replay it.

## Verifying by hand

```powershell
python scripts/tools/install.py --build --all
# onboarding: clear app data so first-run runs again
adb shell pm clear apex.browser.slions.agent   # package of the agent variant
python scripts/tools/launch.py --restart --all
```

Then walk the four screens (the last one opens the system default-apps screen — come
back and the tile ticks), finish, and the browser should open with the tour over the
bottom bar. Settings → General → "Show the tour again" replays it.
