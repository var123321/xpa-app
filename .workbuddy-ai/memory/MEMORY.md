# Apex Browser (Fulguris fork) — project notes

Only what is easy to get wrong. Detail lives in the daily logs.

## Don't "fix" these
- `suggestion_popup_bg.xml` 15dp vs 16dp radii is deliberate (concentric inside the 1dp stroke).
- `AppTheme.BLACK(3) == DARK(3)` is harmless — `EnumPreference` persists the enum *name*.
- `ThemeInitializer` keys on `savedInstanceState`, not `onCreate(null)`.
- `${added}`/`${c}`/`${total}` in `homepage.html` are JS template literals, not Mezzanine tokens.
- `IntEnum` backs **12 enums** — not dead code.
- Pack share (`cpEncode`): `e`=emoji, `a`=accent; `cpAccent()` maps legacy names to mint.
  Emoji picker + pack icons are user data.
- `BookmarkPageFactory` (library version) was never merged into `app`; it references
  `attr/settingsDescriptionColor`, which doesn't exist in `app/src/main/res`. Debug builds
  fine — only bites if you merge it back.

## Landed fixes — don't regress
- `ThemedActivity` syncs night mode for explicit themes (was DEFAULT only).
- `ThemeUtils.getColor()` returned `0` for everyone (unassigned `sTypedValue`); now uses
  `context.theme.resolveAttribute(...)`. Also repaired `ThemedSettingsActivity`,
  `BackgroundDrawable`, `IncognitoPageFactory` and `TabsDesktopAdapter` (real surface, not black).
- `TabInitializer.url()` stores `fulguris://home`; `isSpecialUrl()` must match scheme+host and
  `tabInitializerForSpecialUrl` both the `file://` and scheme forms.
- `TwoLineAutocompleteViewHolder` scrollbar hack: `applicable = false` guard.

## Animation (2026-10-17/18)
- `apex.browser.animation`: `SpringInterpolators` + `PremiumAnimations`.
- `PremiumProgressBar` is a drop-in `ProgressBar` (`progress` property, `mProgressColor` field).
- Press depth: **0.97 rows/cards, 0.92 small icon buttons**. Don't deepen rows.
- Dialogs animate only via `MaterialAlertDialogBuilder.launch()`. The tabbed dialog bypasses it
  (issue #662) — leave it alone.
- **Measured, don't re-litigate:** progress line `y=2387..2393` = 7px = 2dp, `x=133` = 38dp =
  `settings_progress_inset`, colour `#0E9F6E` over the pill reading `(72,157,114)` — `g-b` is
  only 43, so green detectors need a low threshold. Dialog entrance mid-ramp: card 891px vs
  1038px settled (0.858 vs declared 0.88), text 218 vs 0 → alpha ≈ 0.13.
- `window_animation_scale` is **not** honoured by `windowAnimations` (20× changed nothing).
  Gate on the *animator* scale: `= if (animationsEnabled) AnimationDialogPremium else 0`.
  `0` not "skip" — skipping falls back to Material's own animation. `else 0` unverified.

## Bottom sheets
- No public interpolator hook: the settle runs on a private `ValueAnimator` and the bytecode
  has no `Interpolator.` references. Reflection or subclassing — both rejected.
- `BottomSheetExtensions.applyPremiumSheetPhysics()`: `significantVelocityThreshold` 500 → **700**,
  at all four sites. Judgement call, unverified for feel — revisit first if dismissal is sticky.
- `hideFriction` is inert for the drawers: `shouldHide()` returns true immediately when
  `skipCollapsed` is set, which `createBottomSheetDialog()` does.

## Conventions
- **`setOnTouchListener` holds one listener.** Never call `pressScale()` on a view that owns
  one — it silently replaces it. That killed the tabs button's long-press release (flag stuck
  true → FABs never auto-hide) and the More button's swipe-to-open-menu. Add the feedback
  inside the bespoke listener. `setOnClickListener` is a separate slot and is safe.
- **Zero hardcoded `android:text`/`hint`/`title`/`contentDescription` in `res/layout`** (Crowdin).
  Runtime-overwritten placeholders use `tools:text`.
- `<xliff:g>` for placeholders; root `<resources>` carries `tools:ignore="MissingTranslation"`.
- Digit-only counts (e.g. `TabCountView`) need a `<plurals>` `contentDescription`.

## Tests
`./gradlew testSlionsFullAgentDebugUnitTest` runs without a device. Baseline is **50/67**;
the 17 failures are all pre-existing: 11 Robolectric tests die on
`Unsupported class file major version 61` (Robolectric 4.4 vs Java 17 — the whole
Robolectric half of the suite is dead), 5 `AbpBlockerTest` assertions fail on HEAD too,
and `CloseableExtensionsTest` has no runnable methods. Don't read a green run as coverage
of view/Context behaviour.

Bumping Robolectric 4.4 → 4.15.1 **compiles fine** and is the fix, but 4.15.1 fetches a
**199 MB** `android-all-instrumented:15-robolectric-12650502-i7` on first run. Reverted
because this environment throttles to 3.5–26 KB/s (≈2–16 h, measured twice) and it hangs
silently instead of failing. Pre-fetch that jar into `~/.m2` on a fast connection to finish
it — don't retry the download here.

## Device / capture
- `adb` is not on PATH but is at `C:\Users\w\AppData\Local\Android\Sdk\platform-tools\` — export
  it before running `scripts/`. PHK110 = `adb-581ef4d9-aHTwdr._adb-tls-connect._tcp` (1240x2772
  @560dpi).
- `screencap` raw = 13.7MB / 6-9s; `screencap -p` = 366KB / 1.2s. Capture PNG and decode with
  `scratch/png_decode.py` (stdlib; pip is SIGTERM'd in the sandbox).
- `scratch/pb_probe.py` (`raw`/`burst`/`analyze`/`topng`) and `scratch/slow_server.py` +
  `adb reverse tcp:8099 tcp:8099` give a deterministic loading state and raise the download
  dialog via `Content-Disposition: attachment` — a dialog with **zero taps**.
- **Verify `topResumedActivity` is our package before every capture.** Shared device; a burst
  once caught the user's Facebook feed. Delete such frames unexamined. Every `am start` adds a tab.
- Wake first: `KEYCODE_WAKEUP`, `wm dismiss-keyguard`, raise `screen_off_timeout`. On battery
  `svc power stayon` does nothing. A sleeping device causes bogus "wrong app in foreground" fails.
- PHK110 quirks: `uiautomator dump` fails (raw `input tap` only); `input swipe` below y≈700
  triggers the system home gesture.
- PHK110 `dumpsys activity top` is unreliable for this app → reload/stop-button tests report
  `NOTFOUND`. Not a code bug; they pass 26/26 on the SM-A225F.
