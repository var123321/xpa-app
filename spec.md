<USER_REQUEST>
# APEX BROWSER — HOME SCREEN, TOOLBAR & SEARCH SCREEN (iOS STYLE · COMPOSE CUPERTINO + HAZE 2)

> Paste this whole file to the AI coding agent working inside my Fulguris Android project.
> Everything needed is in this one file. Build ONLY these 3 parts: **Home screen**, **bottom Toolbar**, **Search screen**.

---

## ARCHITECTURE (mandatory)

Build these 3 parts in **Jetpack Compose**, using exactly these modules:

**1. Compose Cupertino**: adaptive components layer for native iOS spring mechanics and controls.
**2. Haze 2.0.1, split modules**: hardware-accelerated translucent background blur.

```kotlin
// app/build.gradle.kts
android {
    buildFeatures { compose = true }
}
plugins {
    id("org.jetbrains.kotlin.plugin.compose") // Kotlin 2.x Compose compiler (match the project's Kotlin version)
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:<current>"))
    implementation("androidx.activity:activity-compose:<current>")

    // iOS controls + spring mechanics
    implementation("io.github.alexzhirkevich:cupertino-adaptive:0.1.0-alpha04")

    // Haze 2.0.1 (split modules)
    implementation("dev.chrisbanes.haze:haze:2.0.1")                 // core: HazeState, hazeSource, HazeInput
    implementation("dev.chrisbanes.haze:haze-blur:2.0.1")            // Modifier.hazeBlur
    implementation("dev.chrisbanes.haze:haze-blur-materials:2.0.1")  // HazeMaterials.thin() / regular() …

    implementation("io.coil-kt.coil3:coil-compose:<current>")        // favicons (skip if Coil/Glide is already used)
}
```

> ⚠️ **Artifact name:** in Haze 2.x the materials module is **`haze-blur-materials`**. `dev.chrisbanes.haze:haze-materials:2.0.1` does **not** exist (that was the Haze 1.x name) and will fail the build.

---

## CRITICAL CORE CONSTRAINTS

1. **Integrate, don't rewrite.** Fulguris stays a Kotlin + View app. Compose is added *into* it: the Home screen, the bottom Toolbar and the Search screen are Compose UI hosted with `ComposeView` inside the existing browser activity/fragments. Everything else keeps working exactly as before: WebView engine, tabs, sessions, ad blocker, incognito, bookmarks, history, downloads, settings, userscripts.

2. **The WebView stays the real Fulguris WebView.** Show it in Compose with `AndroidView`, reusing the existing per-tab WebView instances. Never create a new WebView on recomposition (use `remember` / keep the tab's instance), and never break tab switching, session restore or incognito isolation.

3. **Force the iOS look on Android.** `AdaptiveTheme` defaults to **Material 3 on Android** and Cupertino only on iOS, so without changes the app will look like Android. Set the adaptive target to Cupertino at the root:
   ```kotlin
   AdaptiveTheme(
       target = Theme.Cupertino,               // force iOS widgets on Android
       cupertino = CupertinoThemeSpec(/* colours, typography from ApexTokens */),
       material = MaterialThemeSpec(/* unused, keep in sync */),
   ) { ApexApp() }
   ```
   Or use the `Cupertino*` widgets directly (from the `cupertino` module that `cupertino-adaptive` brings in): `CupertinoSwitch`, `CupertinoButton` (filled / plain), `CupertinoDropdownMenu`, `CupertinoTextField` / search field, `CupertinoBottomSheet`, `CupertinoActivityIndicator`. Confirm the exact parameter names against the library source. **Check on an Android phone that every control looks like iOS.**

4. **Every translucent surface uses Haze 2** (toolbar, compact toolbar pill, search engine pull-down menu, mascot speech bubble, edge-swipe chevron, sheets):
   ```kotlin
   val hazeState = rememberHazeState()
   Box {
       BrowserContent(Modifier.fillMaxSize().hazeSource(hazeState))  // home list / WebView host
       Toolbar(
           Modifier.hazeBlur(
               input = HazeInput.Sources(hazeState),
               style = HazeMaterials.thin(),        // or regular()
           )
       )
   }
   ```
   - Use the **typed Haze 2 API** (`Modifier.hazeBlur`, `HazeInput`, `HazeBlurStyle`, package `dev.chrisbanes.haze.blur`). The Haze 1.x `Modifier.hazeEffect { }` DSL and `HazeTint` were **removed**. Don't copy 1.x examples.
   - Blur is only reliable on Android 12+. Below that, or when blur is disabled, Haze draws the **fallback scrim**. Set `fallbackColorEffect` to about 92% of the surface colour so text stays readable.
   - **Verify on a real device that the WebView is actually blurred behind the toolbar.** If `AndroidView` content isn't captured, use `HazeInput.Backdrop(hazeState)` (experimental, behind `HazeFeatureFlags.isPlatformBackdropEnabled`) or the opaque fallback. Never ship a see-through, unreadable bar.
   - Use `HazePerformanceMode.Default`; set `expandLayerBounds` only if edges look wrong.

5. **Library compatibility.** `cupertino-adaptive:0.1.0-alpha04` is an alpha from **April 2024** (built with Kotlin 1.9.23 / Compose 1.6.1) and is no longer updated.
   - Use the project's current Compose BOM and test it for real.
   - If the build doesn't resolve or the app crashes at runtime (`NoSuchMethodError`, `AbstractMethodError`…), **report it** and switch to the maintained fork with the same API, `io.github.schott12521:cupertino-adaptive`.
   - **Never silently replace the iOS controls with Material ones.**

6. **One token source.** Put every colour (light + dark), spacing, radius, type style and motion value in a single Kotlin `object ApexTokens` (PART 0), and feed it into `CupertinoThemeSpec`. **No hard-coded colours, sizes or durations inside composables.** A hard-coded value fails review.

7. **Performance (60 fps with blur on a mid-range phone).**
   - `LazyColumn` / `LazyVerticalGrid` with stable `key`s and `contentType`.
   - Animate with `graphicsLayer` (scale, alpha, translation), not layout size, where possible.
   - Hoist state; never recompose the WebView host while scrolling.
   - Check recomposition counts in Layout Inspector.
   - Images through Coil with caching.

8. **Insets & keyboard.**
   - `WindowCompat.setDecorFitsSystemWindows(window, false)`.
   - `windowSoftInputMode="adjustResize"`.
   - Use `Modifier.navigationBarsPadding()`, `imePadding()` and `WindowInsets.systemBars`.
   - The search field must open the keyboard on **one tap**: `FocusRequester.requestFocus()` + `LocalSoftwareKeyboardController.current?.show()` in the same frame as the tap.

9. **Motion.**
   - Cupertino springs for controls (switch, buttons, menus).
   - Everything else uses the `ApexTokens.motion` durations and easings (`tween` with `CubicBezierEasing`, or `spring`).
   - If `Settings.Global.ANIMATOR_DURATION_SCALE == 0` ("Remove animations"), use `snap()` / no animation everywhere.

10. **Font.** Apple's SF Pro may NOT be bundled in an Android app (licence). Use **Inter** (variable font in `res/font`) as the closest match.

11. **Accessibility.**
    - Touch targets ≥ 44dp (`Modifier.minimumInteractiveComponentSize()`).
    - `contentDescription` on every icon button; `Role.Switch` on switches.
    - Full RTL for Arabic (URLs stay left-to-right); respect font scaling.

12. **Honesty and testing.**
    - No fake data, no placeholder buttons that do nothing.
    - After each part: run `./gradlew assembleDebug lint test`, fix every error, and check on an emulator in light + dark mode, portrait + landscape, on a 360dp-wide phone.
    - At the end, report what you built, the exact commands you ran with their results, and what still doesn't work (including any library problems from point 5).

---

## PART 0 — Design tokens (do this first, the 3 screens use only these)

Put every value in `object ApexTokens` (Kotlin), and feed it into `CupertinoThemeSpec`. **A hard-coded colour, size or duration inside a composable fails review.**

**Font:** Apple's SF Pro may NOT be bundled in an Android app (licence). Use **Inter** (variable font, res/font) as the closest match. Letter-spacing −0.011em on body text. Never heavier than bold (700); labels and buttons use semibold (600).

**Type ramp (sp):** largeTitle 34 bold · title2 22 bold · headline 17 semibold · body 17 · callout 16 · subhead 15 · footnote 13 · caption 12 semibold UPPERCASE (+0.03em).

**Colours** (`ApexTokens.colors.light` / `.dark`, picked with `isSystemInDarkTheme()` or the app theme setting):
| Token | Light | Dark |
|---|---|---|
| ds_bg_app (screen background) | #F2F2F7 | #000000 |
| ds_bg_surface (cards, rows) | #FFFFFF | #1C1C1E |
| ds_bg_fill (fills on cards) | #EBEBF0 | #2C2C2E |
| ds_bg_field (address field) | #E9E9EE | #2C2C2E |
| ds_text_primary | #000000 | #FFFFFF |
| ds_text_secondary | #8A8A8E | #8D8D93 |
| ds_separator (0.5dp lines) | #4A3C3C43 (29%) | #A6545458 (65%) |
| ds_fill_control (grey buttons) | #1F767680 (12%) | #3D767680 (24%) |
| ds_tint (systemBlue) | #007AFF | #0A84FF |
| ds_green | #34C759 | #30D158 |
| ds_orange | #FF9500 | #FF9F0A |
| ds_pink | #FF2D55 | #FF375F |
| ds_purple | #AF52DE | #BF5AF2 |
| ds_red | #FF3B30 | #FF453A |

Group colours: green, blue, orange, pink, purple, always with **white** emoji/icons on top (like the iOS Settings app).

**Spacing (dp, 4/8 rhythm):** 2 · 4 · 8 · 12 · 16 · 20 · 24 · 32. Screen side padding 20dp.
**Radius (dp):** 10 · 14 · 18 · 22 · sheet 32 · pill.
**Motion:**
- Durations: press 90 · fast 140 · base 220 · enter 320 · exit 220 ms.
- Easings: enter = CubicBezierEasing(0.22f,1f,0.36f,1f) · exit = CubicBezierEasing(0.55f,0f,1f,0.45f) · move = CubicBezierEasing(0.65f,0f,0.35f,1f).
- Springs only for small settles (`spring(dampingRatio = 0.75f, stiffness = 500f)`); controls use Cupertino's built-in springs.
- If `Settings.Global.ANIMATOR_DURATION_SCALE == 0`, skip every animation.

**Surfaces:** flat. Cards are white (#1C1C1E dark) on the grey background, **no borders, no 3D edges, no gradients, no glow, no background blobs**. At most a hairline shadow in light mode; none in dark mode. **Translucent floating surfaces use Haze** (see constraint 4).

**Press feedback:** buttons dim to 55% opacity; cards shrink to 0.97 with a slight darken; icon buttons dim to 40% and scale to 0.9.

**Touch targets** ≥ 44dp. RTL for Arabic (URLs stay left-to-right). Respect font scaling.

---

## PART 1 — HOME SCREEN

```
┌────────────────────────────────────────┐
│ (mascot)  TUESDAY, OCTOBER 27     (☾)  │  ← header
│           Good afternoon 👋            │
│ ┌────────────────────────────────────┐ │
│ │ (🛡)  Protection on ▾        [●──] │ │  ← protection card
│ │       1,284 ads blocked today      │ │
│ └────────────────────────────────────┘ │
│ Quick Access                           │  ← large title
│ 27 sites · 5 groups          [Manage]  │
│ ┌────────────────────────────────────┐ │
│ │ [📦] Community packs       ⛩️🎬📚 │ │
│ └────────────────────────────────────┘ │
│ [⛩️] Anime 6 ─────────────────── (⌄)  │  ← group header
│ ╭─────────╮ ╭─────────╮ ╭─────────╮    │
│ │ [MAL]   │ │ [AL]    │ │ [CR]    │    │  ← widget tiles in the brand colour,
│ │         │ │         │ │         │    │    white app icon top-left,
│ │MyAnime… │ │AniList  │ │Crunchy… │    │    name + domain bottom-left
│ ╰─────────╯ ╰─────────╯ ╰─────────╯    │
└────────────────────────────────────────┘
```

Background: ds_bg_app. Build the whole screen as **one `LazyVerticalGrid`** (`GridCells.Fixed(3)` on phones). The header, cards and group headers are full-width items (`span = { GridItemSpan(maxLineSpan) }`); the site cards are normal grid items. Add `Modifier.hazeSource(hazeState)` so the toolbar can blur it. 20dp side padding, 32dp between sections, and bottom content padding = toolbar height + nav bar inset, so the toolbar never covers the last row.

### 1.1 Header
- **Character "Buddy" (44dp)** on the left. Duolingo-style: simple, bold, friendly, with a clear silhouette and exaggerated features.
  - **Design:** a round blue body (#4B8BFF, flat two-tone with a darker side #3A72E8), a light belly (#A7C9FF), two little feet (#2D60D4), two small arms, a curly tuft on top, **big white eyes** with large dark pupils (#17203F) and two highlights each, thick rounded eyebrows, pink cheeks (#FF9CC2) and an expressive mouth. **No ears, no antenna.**
  - **Separate layers** (each animates on its own): feet · body (shade, belly, gloss) · tuft · arm-L · arm-R · cheeks · eye-L / eye-R (sclera, pupil, highlights) · **lid-L / lid-R** (body-coloured, slide down and tilt) · **brow-L / brow-R** · **mouth** (visemes + emotion shapes) · fx (tear, sparkles, anger mark, z z z) · accessories (hats, sunglasses, umbrella, pumpkin).
  - **State machine** (input `state`, plus `speech` text and an optional gaze):
    | State | Behaviour |
    |---|---|
    | idle | subtle breathing (scaleY 1→1.03, 3.2s), random blinks (every 2.2–5.4s, sometimes double), looks around (pupils move every 1.6–4s), tuft sways |
    | listening | leans in (rotate −3°), brows up, tuft perks, eyes look down at the input, small "o" mouth |
    | talking | small body bob; **mouth lip-syncs to the text**: a/i → A (open), e → E (wide), o/u → O (round), m/b/p → M (closed), other letters alternate A/E, spaces/punctuation → rest (62ms per character) |
    | happy | two hops with squash and stretch, ^ ^ eyes, big grin with teeth + tongue, arms out |
    | excited | keeps jumping, both arms waving, 4 yellow sparkles popping |
    | sad | droops (scaleY 0.96), brows and lids tilt up in the middle, frown, a tear runs down |
    | angry | V brows, flat tilted lids, gritted teeth, red cheeks, quick shake, red anger mark |
    | sleepy | heavy lids (62% closed), slow deep breathing, tiny mouth, floating z z z |
    | surprised | pops up, brows high, smaller pupils, round O mouth, arms out |
  - **Pose table:** each state sets lid amount, lid tilt, brow lift/tilt, mouth shape and arm angles. Transitions between poses use springs (brows 220ms, arms 350ms, lids 220ms; blinks 70ms).
  - **Triggers in the header:**
    - start → idle
    - tap → **talking** (a speech bubble with real info, lip-synced: "1,284 ads blocked today", "It's 14:32", "24° outside", "Hold me to try outfits") → idle
    - every 10th tap → **excited** + confetti
    - protection off → **sad**; protection back on → **excited** (1.6s)
    - 30s without touch → **sleepy**; touch → **surprised** → idle
    - very fast scroll → **surprised**
    - pupils follow the finger
    - long-press cycles outfits (Santa in December, pumpkin at Halloween, party hat at New Year, sunglasses when sunny, umbrella when it rains, beanie when it snows)
  - **No chatbot text and no AI features.** The bubble only shows real app info.
  - **How to build it (pick one, same layers + states):**
    1. **Rive (recommended):** draw the layers in Figma (separate eye, lid, brow, mouth, arm groups), import into Rive, build a State Machine `Buddy` with a number input `state` (0 idle … 8 surprised), a trigger `blink`, numbers `lookX` / `lookY` (−1…1) and a number `viseme` (0 rest, 1 A, 2 E, 3 O, 4 M). Play it with `app.rive:rive-android` (`RiveAnimationView` in a `ComposeView`/`AndroidView`), and drive `viseme` from the speech text in code.
    2. **Pure Compose:** port APPENDIX A. Layers become `Canvas` paths; state changes use `updateTransition` + `animateFloat`; idle loops use `rememberInfiniteTransition`; blinks and look-around come from `LaunchedEffect` timers; visemes from a coroutine stepping through the text.
  - Respect "Remove animations": a static idle pose, no loops.
- **Date:** caption style, grey, UPPERCASE, phone language: "TUESDAY, OCTOBER 27".
- **Greeting:** large title (about 28–30sp bold, tracking −0.022em) + " 👋". Good morning (05–12) / Good afternoon (12–18) / Good evening (18–22) / Hey, night owl (22–05). Updates every minute.
- **Theme button** on the right: a 44dp round `CupertinoButton` (plain), ds_fill_control background, blue moon (light mode) or blue sun (dark mode). Tap switches the theme.

### 1.2 Protection card
- White card, radius 22, padding 16.
- Left: 48dp rounded square (radius 16), **green** with a white shield icon (red with a crossed shield when off), plus a small green dot on its corner when on.
- Text: "Protection on" (15sp semibold) + chevron ▾ · below: "**1,284** ads blocked today" (13sp grey; the number counts up when the screen opens). Off: "Protection paused" / "Ads and trackers may load".
- Right: **`CupertinoSwitch`** (51×31dp, green track when on, ds_fill_control when off, white 27dp knob with a soft shadow, spring slide; the knob stretches while pressed).
- Tap the card: it expands (`AnimatedVisibility(expandVertically + fadeIn)`, 320ms move) to show 3 tiles in a row (ds_bg_fill, radius 16): **Trackers 392 · Data saved 42.7 MB · Time saved 11 min**, each with a 28dp coloured icon square (blue, orange, pink) and a 16sp bold value.
- Use the real ad-blocker counts from Fulguris if available.

### 1.3 Quick Access title row
- "Quick Access": large title (34sp bold, tracking −0.022em), **no underline or highlight stroke**.
- Below, in one row: "27 sites · 5 groups" (13sp grey) on the left, **Manage** on the right: a filled **blue** `CupertinoButton` pill (44dp, white semibold text, gear icon) that opens Manage library.

### 1.4 Community packs card
- White card, radius 18, padding 12.
- 44dp purple rounded square with 📦, "Community packs" (15sp semibold) + "Add a whole collection of sites in one tap" (12sp grey, 1 line), and 3 small grey circles with ⛩️ 🎬 📚 on the right (hidden on screens narrower than 380dp).
- Opens the Community packs screen.

### 1.5 Collection groups
- **Header row:**
  - 44dp emoji tile (radius 11) in the group colour (green / blue / orange / pink / purple)
  - group name (22sp bold) + site count (13sp grey)
  - a thin hairline filling the space
  - a 36dp round fold button with a chevron that rotates −90° when folded
- **Folding:** `AnimatedVisibility(expandVertically / shrinkVertically + fade)`, 320ms move. Folded content is removed from the semantics tree, so TalkBack skips it.
- **Folded:** a white row (52dp) with up to 5 overlapping round logos + "MyAnimeList, AniList, Crunchyroll…" in grey.
- **Empty group:** dashed rounded box with "This group is empty" + "Add sites from Manage or install a community pack."
- **NO "Add site" tile inside groups.**

### 1.6 Site cards (iOS widget tiles)
- Grid: **3 per row on phones**, 4 on tablets, 6 on large screens, 12dp gaps. Pick the column count from `LocalConfiguration.screenWidthDp` / `BoxWithConstraints`; give each item `key = site.domain`.
- **Tile:** square (`aspectRatio(1f)`), **radius 22**, filled with the **site's brand colour** (one solid tile, never split into a colour part and a white part). A soft vertical sheen on top: white 16% at the top → transparent at 45% → black 8% at the bottom. Shadow: 0 1 2 rgba(0,0,0,.06) + 0 8 18 −12 tinted with the brand colour (no shadow in dark mode, just a 0.5dp light hairline).
- **Very light brands** (luminance > 0.86, e.g. Kitsu, Wikipedia, Medium): white → brand gradient with a 0.5dp hairline, so they don't disappear on the grey background.
- **App icon:** top-left, 12dp in. A **white squircle 42dp, radius 11**, soft shadow, with the site's logo (~26dp) centred inside. Every site looks consistent this way, whatever its favicon shape.
- **Text:** bottom-left, 12dp in, 10dp from the bottom. Name 14sp semibold, 1 line; domain without www 11sp at 70% opacity, 1 line. **White text on dark brand colours, #16131D on light ones**, chosen automatically from the colour's luminance.
- **No ⋯ button on touch screens.** Long-press (with `HapticFeedbackType.LongPress`) opens a menu: Open · Copy link · Remove (Remove shows a snackbar with **Undo**). The menu closes on a tap anywhere outside it, on Esc/back, or after scrolling more than 40dp. With a mouse, a small round ⋯ appears top-right on hover.
- **Tap:** shrink to 0.95 + slight darken (`graphicsLayer` via `animateFloatAsState`), then open the site. Hover (mouse): lift 2dp.
- **Logos:** `https://www.google.com/s2/favicons?domain=DOMAIN&sz=128`, falling back to `https://icons.duckduckgo.com/ip3/DOMAIN.ico`, then to the site's initials. Shimmer while loading. Load with Coil `AsyncImage` (memory + disk cache).
- Tiles fade and slide up on first load, 25ms apart.

---

## PART 2 — BOTTOM TOOLBAR (iOS Safari style, ONE row, NO arrows)

```
┌──────────────────────────────────────────────┐
│ [3]   ( 🛡    🔒 anilist.co           ↻ )   ⚡ │
└──────────────────────────────────────────────┘
         scroll down →   ( 🔒 anilist.co )
```

- **Panel:** floats 10dp from the screen sides and 8dp above the navigation bar. Radius 30, padding 5, about 56dp tall.
  - Material: **Haze** `Modifier.hazeBlur(input = HazeInput.Sources(hazeState), style = HazeMaterials.thin())` over the content, tinted with ds_bg_surface at about 88% (92% in dark mode). Fallback scrim ≈ 92% surface below Android 12.
  - 0.5dp hairline border, shadow 0 10 30 −10 rgba(0,0,0,.22).
- **Left: Tabs button** (44dp): a 24dp rounded-square outline (2dp stroke, radius 7) with the tab count (12sp bold), in **blue**. Opens the tab switcher.
- **Centre: address field** (44dp tall, fully rounded, fills the space):
  - background ds_bg_field, **tinted 10% with the current site's brand colour** (plain on the home screen)
  - left, **shield icon:** green when protection is on, red-pink when off, with a tiny dark badge (16dp) showing how many items were blocked on this page. Tap = Shield sheet:
    - the count blocked on this page
    - a "Block on this site" switch (an allowlist per site)
    - an Ads / Trackers / Cookie banners / Pop-ups breakdown
    - "Site broken?" and "Blocker settings" buttons
  - centre: grey padlock + the **short domain only** ("anilist.co", 16sp medium), centred. On the home screen: grey magnifier + "Search or type a URL". **Never a long URL.**
  - right: **Download** (blue) on pages with downloadable content, otherwise **Reload** (blue)
  - download progress fills the field in green from the left, with "42% · file.pdf"
  - **swipe the field left or right** to switch tabs (more than 60dp horizontal), with small position dots above the toolbar for 1.3s
  - tap = Search screen
- **Right: ⚡ Menu button** (44dp, blue, `CupertinoButton` plain). Opens the main menu sheet (`CupertinoBottomSheet` with a Haze material), which keeps **Back · Forward · Reload · Share · Home** in its top row.
- **There are NO Back / Forward arrows in the toolbar.**
- **Back / forward = iOS edge swipe** (see APPENDIX C):
  - swipe right from the left 24dp edge = Back; swipe left from the right edge = Forward (flipped in RTL)
  - only starts when that direction is possible
  - a 44dp round chevron with a Haze blur follows the finger and **turns blue at 90dp**; release past 90dp = navigate (light haptic), before = cancel
  - ignore mostly-vertical drags; never fight WebView horizontal scrolling (only start inside the edge zone)
- **Scrolling:** scrolling down (home `LazyGridState`, or the WebView's `setOnScrollChangeListener` fed into Compose state) **shrinks the toolbar into a small 210×34dp pill** showing only "🔒 anilist.co" (13sp); the Tabs and Menu buttons collapse to zero width. Scrolling up, reaching the end of the page or tapping the pill expands it. Animate width, height, radius and the buttons together with `updateTransition` / `animateDpAsState` (320ms move).
- **Landscape:** the same single row, max 640dp wide, 40dp controls.
- **Stealth tab:** a 2.5dp purple ring around the panel; the padlock becomes a glasses icon.
- **Insets:** `Modifier.navigationBarsPadding()` + `WindowInsets.ime`. The toolbar never covers page content, the keyboard or the navigation bar. Pad the WebView bottom by the toolbar height. Snackbars sit above the toolbar (≈88dp expanded, ≈64dp compact).
- **Press feedback:** buttons dim to 40% and scale to 0.9 (`collectIsPressedAsState` + `graphicsLayer`).

---

## PART 3 — SEARCH SCREEN (iOS Safari style)

```
┌──────────────────────────────────────┐
│ ┌──────────────────────────────────┐ │
│ │ [MAL] MyAnimeList        (⧉) (⤴) │ │  ← current page (only from a website)
│ │       myanimelist.net            │ │
│ └──────────────────────────────────┘ │
│ Recent Searches               Clear  │
│ ┌──────────────────────────────────┐ │
│ │ 🕘 exam dz                       │ │
│ │ 🕘 frieren season 2              │ │
│ └──────────────────────────────────┘ │
│ Recently Visited                     │
│ ┌──────────────────────────────────┐ │
│ │ [fav] Example Domain             │ │
│ │       example.org                │ │
│ └──────────────────────────────────┘ │
│ ┌────────────────────────────┐       │
│ │ G▾ │ Search or enter webs… ⊗│ Cancel│  ← on the keyboard
│ └────────────────────────────┘       │
├──────────────────────────────────────┤
│              KEYBOARD                │
└──────────────────────────────────────┘
```

**Layout:** a full-screen Compose overlay (`ComposeView` above the browser), ds_bg_app. Content is a top-aligned `LazyColumn`. The search field sits at the **bottom, directly on the keyboard** (`Modifier.imePadding()` + `adjustResize`). 16dp side padding, 26dp between sections. **No title, no coloured dots, no engine chip row, no Favorites grid, no strip behind the field.**

### 3.1 Search field (bottom)
- White rounded rectangle, 46dp tall, **radius 14**, light shadow (none in dark mode), 8dp above the keyboard.
- **Left: engine button:** the selected engine's logo (about 16dp) + a small grey ▾. Tap it to open an **iOS pull-down menu** (`CupertinoDropdownMenu`, with a Haze material) above the field:
  - 250dp wide, blurred material, radius 14, 44dp rows
  - a blue ✓ next to the selected engine, the engine name (16.5sp), its logo on the right
  - Google · DuckDuckGo · Brave · Bing · Wikipedia · YouTube
  - opens with a quick scale from its bottom-left (220ms spring); the choice is saved
- **Text field:** `BasicTextField` / `CupertinoTextField`, 17sp, blue caret (`cursorBrush`), placeholder "Search or enter website name", `KeyboardOptions(keyboardType = KeyboardType.Uri, autoCorrectEnabled = false, capitalization = None, imeAction = ImeAction.Go)`.
- **Clear:** a round grey ⊗ (20dp, #C7C7CC with a white ×) when there's text.
- **"Cancel":** blue, 17sp regular, to the right of the field. Closes the screen.
- **Buddy (44dp) sits on top of the field**, near its right end (peeks up when the screen opens). State: **listening** while the user types (leans in, looks down at the text), **idle** after a 1.2s pause, **happy** when a search or site is opened. Hidden in landscape on short screens. Not tappable.
- **Focus:** a thin 1.5dp blue outline around the field. No thick ring.
- **Text selection colour:** blue at ~26%.
- **Keyboard opens on ONE tap:** show the overlay in the same frame as the tap, then `focusRequester.requestFocus()` + `keyboardController?.show()` (in a `LaunchedEffect` with `awaitFrame()` at most). Select the whole URL with `TextFieldValue(selection = TextRange(0, text.length))`. Never use `delay()`.

### 3.2 Empty field (top → bottom)
1. **Current page card** (only when opened from a website): white card, radius 14, padding 12:
   - favicon (36dp, radius 9)
   - **short title** (17sp semibold; "AniList: Track, Discover…" → "AniList", "Crunchyroll — Watch…" → "Crunchyroll")
   - decoded URL without https:// (13sp grey)
   - two 36dp round grey buttons with blue icons: **Copy link** (turns into ✓ for 1.5s) · **Share**
2. **Recent Searches:** a 22sp bold header + a blue "Clear" (with an Undo snackbar). Then an **inset-grouped list** (white, radius 14), max 4 rows of 48dp: a grey clock icon + the query (16.5sp). Hide the query that's already in the field. Tap = search again.
3. **Recently Visited:** header + list, max 3 rows: favicon (30dp, radius 8), short title + grey domain. **Long-press a row** → a red "Remove" pill appears on the right.
4. List separators: 0.5dp ds_separator, **inset** (starting after the icon), like iOS.
5. If there's nothing to show: centred grey text "Search the web or enter a website name".

### 3.3 While typing (grouped like Safari, top → bottom)
- Section labels: 13sp semibold, UPPERCASE, grey.
- **TOP HIT:** one large row (40dp icon, semibold title). Either the website being typed (blue globe tile + "Go to website"), or the first Quick Access site whose name or domain starts with the text (its logo + domain).
- **{ENGINE} SEARCH** (e.g. "GOOGLE SEARCH"):
  - the query (magnifier icon) + up to 3 matching recent searches (clock icon)
  - **the typed part is grey and regular, the rest is semibold** (Safari style)
  - a grey ↖ on the right puts the suggestion in the field without searching
- **SITES AND HISTORY:** up to 2 more Quick Access matches + 3 history matches, with cleaned titles. No duplicates across groups.
- Update on every keystroke (debounce ≤ 50ms; compute with `remember(query)` / `derivedStateOf`).

### 3.4 Logic
- On a web page, the field shows the **decoded** URL (`URLDecoder.decode` in try/catch), **fully selected** so typing replaces it, scrolled to the start. On a Google / Bing / DuckDuckGo / Brave / YouTube / Wikipedia results page, it shows the **search words**, not the URL. Never show `%E2%80%9D`-style text.
- **URL vs search:** no spaces AND (http(s)://, name.tld, localhost:port or an IP address) = URL; add https:// if missing. Everything else = `engineUrl + URLEncoder.encode(text, "UTF-8")`, encoded ONCE and never wrapped in quotes.
- **Go on the unchanged current URL = reload**, never search for it.
- **History:**
  - never save blocked or error pages, `about:blank`, or anything from Stealth/incognito tabs
  - http, https, www., a trailing slash and #hash all count as one page; keep the newest
  - delete old junk entries whose titles start with `Search "http`
- **Stealth tab:** a small purple pill at the top: "🕶️ Stealth tab · nothing you search is saved".
- **Animations:** `AnimatedVisibility` — the screen fades in (180ms) with the content sliding up 8dp; it fades out with the content sliding down (200ms). With reduced motion, everything is instant.
- **Back gesture / Esc** (`BackHandler`): closes the engine menu first, then the screen.

Port the exact functions in **APPENDIX B** to Kotlin.

---

## CHECKLIST (test on an emulator, light + dark, portrait + landscape, 360dp phone)

**Home**
- [ ] Buddy character: separate layers; idle breathes, blinks, looks around; tap → talking with lip-sync; protection off → sad, on → excited; idle 30s → sleepy; no chatbot text
- [ ] Uppercase grey date + large greeting; round blue theme button
- [ ] Protection card with a `CupertinoSwitch` (51×31); tap expands the 3 tiles
- [ ] "Quick Access" large title with no stroke; blue Manage pill
- [ ] Groups fold with a height animation; folded row with logos; empty-group message
- [ ] **Widget tiles, 3 per row**: one brand-colour square, white app icon, auto white/dark text, long-press menu that closes on outside tap, Remove with Undo
- [ ] No "Add site" tile; no gradients, borders or 3D edges anywhere

**Toolbar**
- [ ] One row: Tabs · address field · Menu. **No arrows**
- [ ] Edge swipe back/forward with the chevron that turns blue at 90dp
- [ ] Short domain only, tinted field, shield badge, reload/download button
- [ ] Shrinks to a 210×34 pill on scroll; tap expands
- [ ] Never covers content, keyboard or nav bar

**Search**
- [ ] One tap opens the keyboard; the field sits on the keyboard; Buddy sits on the field and switches to **listening** while you type, idle after a 1.2s pause, happy when you press Go
- [ ] Current page card (short title, copy, share) · Recent Searches · Recently Visited · **no Favorites**
- [ ] Engine pull-down menu with ✓; no chip row
- [ ] Typing shows Top Hit · {Engine} Search · Sites and History, with Safari-style bold completion
- [ ] URL decoded and selected; Go on an unchanged URL reloads; no quotes, no double encoding
- [ ] No duplicates or blocked pages in history

**Architecture**
- [ ] Compose added via `ComposeView`; WebView reused through `AndroidView`; no other screen broken
- [ ] `cupertino-adaptive:0.1.0-alpha04` forced to the Cupertino target: switches, buttons and menus look **iOS on Android**
- [ ] Haze 2.0.1 `haze` + `haze-blur` + `haze-blur-materials`; typed `Modifier.hazeBlur` (no 1.x `hazeEffect`)
- [ ] The toolbar really blurs the WebView/home behind it on a real Android 12+ device; readable fallback below
- [ ] All values come from `ApexTokens`; no hard-coded colours in composables
- [ ] 60 fps scrolling with blur on a mid-range phone; stable keys; the WebView doesn't recompose

**Build**
- [ ] `./gradlew assembleDebug lint test` all pass. Report the real output.

---

# APPENDIX A — Buddy character (layered SVG + state machine; port to Rive or Compose)

```tsx
/**
 * ============================================================================
 *  BUDDY · the Apex character (Duolingo-style, layered + state machine)
 * ============================================================================
 *  One self-contained React file (only needs `react`).
 *
 *  CHARACTER
 *   Simple, bold, friendly: a round blue body with a clear silhouette
 *   (head tuft, little arms, feet), a light belly, and BIG eyes.
 *
 *  LAYERS (each animates on its own, like separate Figma / Rive layers)
 *   feet · body (+ shade, belly, gloss) · tuft · arm-L · arm-R · cheeks
 *   eye-L / eye-R (sclera, pupil, highlight) · lid-L / lid-R · brow-L / brow-R
 *   mouth (visemes + emotion mouths) · fx (tear, sparkles, anger mark, zzz)
 *   accessories (hats, glasses, umbrella, pumpkin)
 *
 *  STATE MACHINE  (input: `state`, trigger data: `speech`, `lookAt`)
 *   idle       breathing, random blinks, looks around
 *   listening  leans in, brows up, tuft perks, eyes look down at the input
 *   talking    mouth syncs to `speech` (a/i→A, e→E, o/u→O, m/b/p→M)
 *   happy      hops, ^ ^ eyes, big grin, arms up
 *   excited    jumps, waves both arms, sparkles
 *   sad        droops, brows + lids tilt up in the middle, a tear
 *   angry      V brows, flat lids, red cheeks, shakes, anger mark
 *   sleepy     heavy lids, slow breathing, z z z
 *   surprised  pops up, brows high, wide eyes, O mouth
 *
 *  Pupils also follow CSS vars --px / --py (−3…3) set by a parent.
 *  Respects prefers-reduced-motion.
 * ============================================================================
 */

import { useEffect, useId, useRef, useState, type CSSProperties } from "react";

export type BuddyState = "idle" | "listening" | "talking" | "happy" | "excited" | "sad" | "angry" | "sleepy" | "surprised";
type Viseme = "rest" | "A" | "E" | "O" | "M";

export type BuddyProps = {
  size?: number;
  state?: BuddyState;
  /** text being "spoken" while state = talking (drives the mouth) */
  speech?: string;
  /** optional fixed gaze (−1…1); otherwise idle looks around */
  lookAt?: { x: number; y: number } | null;
  hat?: "santa" | "party" | "beanie" | null;
  glasses?: boolean;
  side?: "umbrella" | "pumpkin" | null;
  onSpeechEnd?: () => void;
  className?: string;
};

/* ---------------- palette (flat, two-tone like Duolingo) ---------------- */
const C = {
  body: "#4B8BFF",
  shade: "#3A72E8",
  belly: "#A7C9FF",
  feet: "#2D60D4",
  ink: "#17203F",
  white: "#FFFFFF",
  cheek: "#FF9CC2",
  angry: "#FF5A5F",
  tongue: "#FF7A9C",
  tear: "#7CC8FF",
  spark: "#FFD60A",
};

/* eye geometry (viewBox 0 0 100 100) */
const EYE = { y: 45, rx: 11, ry: 12.5, l: 37, r: 63 };

/* per-state pose: lids (0 open … 1 closed), lid tilt, brow lift/tilt, mouth, arms */
const POSE: Record<BuddyState, { lid: number; tilt: number; browY: number; browR: number; mouth: string; armL: number; armR: number; eyes: "open" | "arcs" }> = {
  idle: { lid: 0, tilt: 0, browY: 0, browR: -4, mouth: "smile", armL: 8, armR: -8, eyes: "open" },
  listening: { lid: 0, tilt: 0, browY: -4, browR: -8, mouth: "o-small", armL: 18, armR: -18, eyes: "open" },
  talking: { lid: 0, tilt: 0, browY: -2, browR: -5, mouth: "smile", armL: 14, armR: -14, eyes: "open" },
  happy: { lid: 0, tilt: 0, browY: -4, browR: -8, mouth: "grin", armL: 75, armR: -75, eyes: "arcs" },
  excited: { lid: 0, tilt: 0, browY: -6, browR: -10, mouth: "grin", armL: 115, armR: -115, eyes: "open" },
  sad: { lid: 0.28, tilt: -14, browY: -1, browR: -18, mouth: "frown", armL: -6, armR: 6, eyes: "open" },
  angry: { lid: 0.34, tilt: 18, browY: 3, browR: 20, mouth: "grit", armL: 30, armR: -30, eyes: "open" },
  sleepy: { lid: 0.62, tilt: 0, browY: 1, browR: 0, mouth: "o-tiny", armL: 2, armR: -2, eyes: "open" },
  surprised: { lid: 0, tilt: 0, browY: -8, browR: -6, mouth: "O", armL: 60, armR: -60, eyes: "open" },
};

const visemeFor = (ch: string): Viseme => {
  const c = ch.toLowerCase();
  if ("ai".includes(c)) return "A";
  if ("e".includes(c)) return "E";
  if ("ou".includes(c)) return "O";
  if ("mbp".includes(c)) return "M";
  if (/[a-z0-9]/.test(c)) return Math.random() > 0.5 ? "E" : "A";
  return "rest";
};

const reduced = () => typeof window !== "undefined" && !!window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;

/* ---------------- mouth shapes (centred around x 50, y 64) ---------------- */
function Mouth({ shape }: { shape: string }) {
  const ink = C.ink;
  switch (shape) {
    case "A":
      return (
        <g>
          <path d="M42 61 Q50 75 58 61 Q50 64 42 61Z" fill={ink} />
          <path d="M45.5 67.5 Q50 72 54.5 67.5 Q50 66 45.5 67.5Z" fill={C.tongue} />
        </g>
      );
    case "E":
      return <path d="M40.5 62 Q50 69.5 59.5 62 Q50 64.5 40.5 62Z" fill={ink} />;
    case "O":
      return (
        <g>
          <ellipse cx="50" cy="65" rx="5" ry="6.2" fill={ink} />
          <ellipse cx="50" cy="67.5" rx="3" ry="2.2" fill={C.tongue} />
        </g>
      );
    case "M":
      return <path d="M44 64 Q50 65.5 56 64" stroke={ink} strokeWidth="3.4" fill="none" strokeLinecap="round" />;
    case "grin":
      return (
        <g>
          <path d="M38 60 Q50 80 62 60 Q50 63.5 38 60Z" fill={ink} />
          <path d="M44 70.5 Q50 76.5 56 70.5 Q50 68 44 70.5Z" fill={C.tongue} />
          <path d="M41.5 61.2 Q50 63.8 58.5 61.2 L58 63 Q50 65.2 42 63Z" fill={C.white} />
        </g>
      );
    case "frown":
      return <path d="M42.5 68 Q50 61.5 57.5 68" stroke={ink} strokeWidth="3.4" fill="none" strokeLinecap="round" />;
    case "grit":
      return (
        <g>
          <rect x="40.5" y="61.5" width="19" height="7.5" rx="3.75" fill={ink} />
          <rect x="42.5" y="63" width="15" height="4.5" rx="2" fill={C.white} />
          <path d="M47.5 63v4.5M52.5 63v4.5" stroke={ink} strokeWidth="1.1" />
        </g>
      );
    case "o-small":
      return <ellipse cx="50" cy="64.5" rx="3.4" ry="3.8" fill={ink} />;
    case "o-tiny":
      return <ellipse cx="50" cy="65" rx="2.4" ry="2" fill={ink} />;
    case "smile":
    default:
      return <path d="M42 61.5 Q50 69.5 58 61.5" stroke={ink} strokeWidth="3.4" fill="none" strokeLinecap="round" />;
  }
}

/* ============================================================================
   Component
   ============================================================================ */

export function Buddy({ size = 64, state = "idle", speech, lookAt, hat = null, glasses = false, side = null, onSpeechEnd, className }: BuddyProps) {
  const uid = useId().replace(/:/g, "");
  const pose = POSE[state];
  const [blink, setBlink] = useState(false);
  const [look, setLook] = useState({ x: 0, y: 0 });
  const [viseme, setViseme] = useState<Viseme>("rest");
  const endCb = useRef(onSpeechEnd);
  endCb.current = onSpeechEnd;

  /* ---- idle: random blinks ---- */
  useEffect(() => {
    if (reduced() || pose.eyes === "arcs" || state === "sleepy") return;
    let t = 0;
    const schedule = () => {
      t = window.setTimeout(() => {
        setBlink(true);
        window.setTimeout(() => setBlink(false), 110);
        // sometimes a double blink
        if (Math.random() < 0.18) window.setTimeout(() => (setBlink(true), window.setTimeout(() => setBlink(false), 100)), 240);
        schedule();
      }, 2200 + Math.random() * 3200);
    };
    schedule();
    return () => window.clearTimeout(t);
  }, [state, pose.eyes]);

  /* ---- idle: look around ---- */
  useEffect(() => {
    if (lookAt) return setLook(lookAt);
    if (state === "listening") return setLook({ x: 0.15, y: 0.75 }); // down at the input
    if (state !== "idle" || reduced()) return setLook({ x: 0, y: 0 });
    let t = 0;
    const next = () => {
      const r = Math.random();
      setLook(r < 0.45 ? { x: 0, y: 0 } : { x: Math.random() * 1.6 - 0.8, y: Math.random() * 1 - 0.4 });
      t = window.setTimeout(next, 1600 + Math.random() * 2400);
    };
    t = window.setTimeout(next, 1200);
    return () => window.clearTimeout(t);
  }, [state, lookAt?.x, lookAt?.y]); // eslint-disable-line react-hooks/exhaustive-deps

  /* ---- talking: lip-sync visemes to the speech text ---- */
  useEffect(() => {
    if (state !== "talking" || !speech) return setViseme("rest");
    if (reduced()) {
      setViseme("rest");
      return;
    }
    const chars = Array.from(speech);
    let i = 0;
    const id = window.setInterval(() => {
      if (i >= chars.length) {
        window.clearInterval(id);
        setViseme("rest");
        endCb.current?.();
        return;
      }
      setViseme(visemeFor(chars[i]!));
      i += 1;
    }, 62);
    return () => window.clearInterval(id);
  }, [state, speech]);

  const mouth = state === "talking" && viseme !== "rest" ? viseme : pose.mouth;
  const lid = blink ? 1 : pose.lid;
  const showTuft = !hat;
  const pupil: CSSProperties = {
    transform: `translate(calc((var(--px, 0) * 1.4 + ${look.x * 3.6}) * 1px), calc((var(--py, 0) * 1.4 + ${look.y * 3.2}) * 1px))`,
  };
  const eyesHidden = glasses && pose.eyes === "open";

  /* one eye: sclera + pupil + highlight + clipped lid */
  const Eye = ({ cx, side: s }: { cx: number; side: "l" | "r" }) => {
    const tilt = s === "l" ? pose.tilt : -pose.tilt;
    const clip = `eye-${s}-${uid}`;
    const lidClip = `lid-${s}-${uid}`;
    return (
      <g className="bd-eye">
        <clipPath id={clip}>
          <ellipse cx={cx} cy={EYE.y} rx={EYE.rx} ry={EYE.ry} />
        </clipPath>
        <clipPath id={lidClip}>
          <ellipse cx={cx} cy={EYE.y} rx={EYE.rx + 1.2} ry={EYE.ry + 1.2} />
        </clipPath>
        <ellipse cx={cx} cy={EYE.y} rx={EYE.rx} ry={EYE.ry} fill={C.white} />
        <g clipPath={`url(#${clip})`}>
          <g className="bd-pupil" style={pupil}>
            <circle cx={cx + (s === "l" ? 1 : -1)} cy={EYE.y + 1} r={state === "surprised" ? 5 : 6.4} fill={C.ink} />
            <circle cx={cx + (s === "l" ? 3.4 : 1.4)} cy={EYE.y - 2} r="2.3" fill={C.white} />
            <circle cx={cx + (s === "l" ? -1 : -3)} cy={EYE.y + 3.8} r="1" fill={C.white} opacity=".8" />
          </g>
        </g>
        <g clipPath={`url(#${lidClip})`}>
          {/* eyelid: body-coloured, slides down, tilts for sad / angry */}
          <rect
            className="bd-lid"
            x={cx - 15}
            y={EYE.y - EYE.ry - 30}
            width="30"
            height="30"
            fill={C.body}
            style={{
              transformOrigin: `${cx}px ${EYE.y}px`,
              transform: `rotate(${tilt}deg) translateY(${lid * (EYE.ry * 2 + 1)}px)`,
              transition: blink ? "transform 70ms ease-in" : "transform 220ms cubic-bezier(.3,1.3,.5,1)",
            }}
          />
        </g>
      </g>
    );
  };

  return (
    <svg
      width={size}
      height={size}
      viewBox="0 0 100 100"
      overflow="visible"
      aria-hidden
      className={`bd bd-${state} ${className ?? ""}`}
      style={{ overflow: "visible" }}
    >
      <style>{CSS}</style>

      {/* umbrella (behind) */}
      {side === "umbrella" && (
        <g className="bd-umb">
          <path d="M86 12 L86 70 q0 6 -6 6" stroke="#7B7FA8" strokeWidth="3" fill="none" strokeLinecap="round" />
          <path d="M56 14 A30 22 0 0 1 116 14 q-5 -4 -10 0 q-5 -4 -10 0 q-5 -4 -10 0 q-5 -4 -10 0 q-5 -4 -10 0 q-5 -4 -10 0Z" fill="#FF8FB8" />
        </g>
      )}

      <g className="bd-all">
        {/* feet */}
        <g className="bd-feet">
          <ellipse cx="37" cy="92" rx="9.5" ry="5" fill={C.feet} />
          <ellipse cx="63" cy="92" rx="9.5" ry="5" fill={C.feet} />
        </g>

        <g className="bd-body">
          {/* arms (behind the body edge, pivot at the shoulder) */}
          <g className="bd-arm" style={{ transformOrigin: "20px 56px", transform: `rotate(${pose.armL}deg)` }}>
            <ellipse cx="15" cy="66" rx="6.5" ry="11" fill={C.shade} transform="rotate(14 15 66)" />
          </g>
          <g className="bd-arm" style={{ transformOrigin: "80px 56px", transform: `rotate(${pose.armR}deg)` }}>
            <ellipse cx="85" cy="66" rx="6.5" ry="11" fill={C.shade} transform="rotate(-14 85 66)" />
          </g>

          {/* tuft (silhouette) */}
          {showTuft && (
            <g className="bd-tuft">
              <path d="M47 17 C43 9 46 4 52 3 C49 7 50 11 53 14 Z" fill={C.body} />
              <path d="M53 16 C55 9 60 7 64 9 C60 10 58 13 57 17 Z" fill={C.shade} />
            </g>
          )}

          {/* body */}
          <clipPath id={`body-${uid}`}>
            <path d="M50 14 C75 14 88 32 88 55 C88 78 72 93 50 93 C28 93 12 78 12 55 C12 32 25 14 50 14Z" />
          </clipPath>
          <path d="M50 14 C75 14 88 32 88 55 C88 78 72 93 50 93 C28 93 12 78 12 55 C12 32 25 14 50 14Z" fill={C.body} />
          <g clipPath={`url(#body-${uid})`}>
            <ellipse cx="100" cy="68" rx="24" ry="42" fill={C.shade} opacity=".55" />
            <ellipse cx="50" cy="88" rx="24" ry="13" fill={C.belly} />
            <ellipse cx="31" cy="27" rx="12" ry="6" fill="#fff" opacity=".28" transform="rotate(-24 31 27)" />
          </g>

          {/* cheeks */}
          <ellipse cx="23" cy="60" rx="6" ry="3.6" fill={state === "angry" ? C.angry : C.cheek} opacity={state === "angry" ? 0.8 : 0.85} className="bd-cheek" />
          <ellipse cx="77" cy="60" rx="6" ry="3.6" fill={state === "angry" ? C.angry : C.cheek} opacity={state === "angry" ? 0.8 : 0.85} className="bd-cheek" />

          {/* eyes */}
          <g className="bd-eyes" style={{ opacity: pose.eyes === "open" && !eyesHidden ? 1 : 0 }}>
            <Eye cx={EYE.l} side="l" />
            <Eye cx={EYE.r} side="r" />
          </g>
          {/* happy ^ ^ eyes */}
          <g style={{ opacity: pose.eyes === "arcs" ? 1 : 0, transition: "opacity .12s" }}>
            <path d="M28 48 Q37 37 46 48" stroke={C.ink} strokeWidth="4.2" fill="none" strokeLinecap="round" />
            <path d="M54 48 Q63 37 72 48" stroke={C.ink} strokeWidth="4.2" fill="none" strokeLinecap="round" />
          </g>

          {/* brows */}
          {!eyesHidden && (
            <g className="bd-brows">
              <rect x="29" y="27" width="16" height="4.6" rx="2.3" fill={C.ink} style={{ transformOrigin: "37px 29px", transform: `translateY(${pose.browY}px) rotate(${pose.browR}deg)` }} className="bd-brow" />
              <rect x="55" y="27" width="16" height="4.6" rx="2.3" fill={C.ink} style={{ transformOrigin: "63px 29px", transform: `translateY(${pose.browY}px) rotate(${-pose.browR}deg)` }} className="bd-brow" />
            </g>
          )}

          {/* mouth */}
          <g key={mouth} className="bd-mouth">
            <Mouth shape={mouth} />
          </g>

          {/* sunglasses */}
          {eyesHidden && (
            <g>
              <path d="M14 42 H26 M74 42 H86" stroke={C.ink} strokeWidth="2.4" strokeLinecap="round" />
              <rect x="25" y="36" width="23" height="16" rx="7" fill={C.ink} />
              <rect x="52" y="36" width="23" height="16" rx="7" fill={C.ink} />
              <path d="M48 42 q2 -2 4 0" stroke={C.ink} strokeWidth="2.4" fill="none" />
              <path d="M29 41 l6 -3 M56 41 l6 -3" stroke="#fff" strokeWidth="2" strokeLinecap="round" opacity=".5" />
            </g>
          )}

          {/* hats */}
          {hat === "santa" && (
            <g>
              <path d="M22 26 C26 6 58 -6 82 6 L74 26 Z" fill="#E5484D" />
              <rect x="18" y="21" width="64" height="11" rx="5.5" fill="#FFF7F2" />
              <circle cx="84" cy="7" r="6.5" fill="#FFF7F2" />
            </g>
          )}
          {hat === "party" && (
            <g>
              <path d="M38 22 L50 -14 L62 22 Z" fill="#34C759" />
              <path d="M42.6 8.5 H57.4 M40.4 15.5 H59.6 M45.2 1.5 H54.8" stroke="#FFD60A" strokeWidth="3" />
              <circle cx="50" cy="-14.5" r="5" fill="#FF8FB8" />
            </g>
          )}
          {hat === "beanie" && (
            <g>
              <path d="M18 30 C18 4 82 4 82 30 Z" fill="#AF52DE" />
              <rect x="16" y="23" width="68" height="11" rx="5.5" fill="#9A44C8" />
              <circle cx="50" cy="5" r="7" fill="#FF8FB8" />
            </g>
          )}
        </g>
      </g>

      {/* ---------- fx layer ---------- */}
      {state === "sad" && <path className="bd-tear" d="M27 56 q3.4 4.6 0 7.4 q-3.4 -2.8 0 -7.4z" fill={C.tear} />}
      {state === "angry" && (
        <g className="bd-mark" style={{ transformOrigin: "84px 18px" }}>
          <path d="M80 14 q4 2 0 4 M88 14 q-4 2 0 4 M82 12 q2 4 4 0 M82 20 q2 -4 4 0" stroke={C.angry} strokeWidth="2.4" fill="none" strokeLinecap="round" />
        </g>
      )}
      {state === "excited" && (
        <g>
          {[
            [8, 20, 0],
            [92, 16, 0.25],
            [96, 54, 0.5],
            [4, 58, 0.75],
          ].map(([x, y, d], i) => (
            <path
              key={i}
              className="bd-spark"
              style={{ animationDelay: `${d}s`, transformOrigin: `${x}px ${y}px` }}
              d={`M${x} ${(y as number) - 6} Q${x} ${y} ${(x as number) + 6} ${y} Q${x} ${y} ${x} ${(y as number) + 6} Q${x} ${y} ${(x as number) - 6} ${y} Q${x} ${y} ${x} ${(y as number) - 6}Z`}
              fill={C.spark}
            />
          ))}
        </g>
      )}
      {state === "sleepy" && (
        <g className="bd-zzz" fill={C.shade} fontFamily="-apple-system,system-ui,sans-serif" fontWeight="800">
          <text x="80" y="20" fontSize="11">z</text>
          <text x="88" y="10" fontSize="14">z</text>
          <text x="97" y="-2" fontSize="17">z</text>
        </g>
      )}

      {/* pumpkin buddy */}
      {side === "pumpkin" && (
        <g>
          <rect x="3" y="72" width="3.4" height="6" rx="1.4" fill="#5B8C3A" />
          <ellipse cx="4.7" cy="87" rx="12" ry="10" fill="#FF9F45" />
          <ellipse cx="4.7" cy="87" rx="4.5" ry="10" fill="#FF8A2B" />
          <path d="M-1.5 84 l3 -3 l3 3 Z M8 84 l3 -3 l3 3 Z" fill="#5A2D0C" />
          <path d="M-1.5 90.5 q6.2 4 12.4 0" stroke="#5A2D0C" strokeWidth="2" fill="none" strokeLinecap="round" />
        </g>
      )}
    </svg>
  );
}

export default Buddy;

/* ============================================================================
   Motion (per-state body animations; every layer has its own timing)
   ============================================================================ */
const CSS = `
.bd *{transform-box:view-box}
.bd-all{transform-origin:50px 94px}
.bd-body{transform-origin:50px 92px}
.bd-arm{transition:transform .35s cubic-bezier(.3,1.4,.5,1)}
.bd-brow{transition:transform .22s cubic-bezier(.3,1.4,.5,1)}
.bd-pupil{transition:transform .25s cubic-bezier(.22,1,.36,1)}
.bd-eyes{transition:opacity .12s}
.bd-cheek{transition:fill .2s, opacity .2s}
.bd-mouth{transform-origin:50px 64px;animation:bd-mouth-in .12s ease-out}
.bd-tuft{transform-origin:52px 17px;animation:bd-sway 3.4s ease-in-out infinite}

/* idle */
.bd-idle .bd-body{animation:bd-breathe 3.2s ease-in-out infinite}
/* listening: lean in, tuft perks */
.bd-listening .bd-all{transform:translateY(1px) rotate(-3deg);transition:transform .3s cubic-bezier(.3,1.3,.5,1)}
.bd-listening .bd-body{animation:bd-breathe 2.4s ease-in-out infinite}
.bd-listening .bd-tuft{animation:bd-perk .5s cubic-bezier(.3,1.6,.5,1) both}
/* talking: little bob */
.bd-talking .bd-body{animation:bd-bob .3s ease-in-out infinite alternate}
/* happy: two hops */
.bd-happy .bd-all{animation:bd-hop .55s cubic-bezier(.3,1.2,.5,1) 2}
/* excited: jumping + waving */
.bd-excited .bd-all{animation:bd-jump .5s cubic-bezier(.3,1.1,.5,1) infinite}
.bd-excited .bd-arm{animation:bd-wave .25s ease-in-out infinite alternate}
.bd-spark{animation:bd-spark .9s ease-out infinite}
/* sad: droop */
.bd-sad .bd-all{transform:translateY(2px) scaleY(.96);transition:transform .5s ease}
.bd-sad .bd-body{animation:bd-breathe 4.6s ease-in-out infinite}
.bd-tear{animation:bd-tear 1.6s ease-in infinite}
/* angry: shake */
.bd-angry .bd-all{animation:bd-shake .09s linear 8}
.bd-mark{animation:bd-throb .6s ease-in-out infinite}
/* sleepy: slow deep breaths */
.bd-sleepy .bd-body{animation:bd-snooze 4.4s ease-in-out infinite}
.bd-zzz text{animation:bd-z 2.7s ease-in-out infinite;opacity:0}
.bd-zzz text:nth-child(2){animation-delay:.9s}
.bd-zzz text:nth-child(3){animation-delay:1.8s}
/* surprised: pop */
.bd-surprised .bd-all{animation:bd-pop .4s cubic-bezier(.3,1.6,.5,1)}
.bd-umb{transform-origin:86px 70px;animation:bd-umb 3s ease-in-out infinite}

@keyframes bd-breathe{0%,100%{transform:scale(1,1)}50%{transform:scale(1.015,1.03)}}
@keyframes bd-snooze{0%,100%{transform:scale(1,1)}50%{transform:scale(1.035,.975)}}
@keyframes bd-bob{from{transform:translateY(0)}to{transform:translateY(-1.6px) scale(1.01,.99)}}
@keyframes bd-hop{0%,100%{transform:translateY(0) scale(1)}35%{transform:translateY(-9px) scale(.97,1.04)}65%{transform:translateY(0) scale(1.06,.94)}}
@keyframes bd-jump{0%,100%{transform:translateY(0) scale(1.05,.95)}45%{transform:translateY(-12px) scale(.96,1.05)}}
@keyframes bd-wave{from{rotate:-14deg}to{rotate:14deg}}
@keyframes bd-shake{0%,100%{transform:translateX(0)}25%{transform:translateX(-1.8px) rotate(-1deg)}75%{transform:translateX(1.8px) rotate(1deg)}}
@keyframes bd-pop{0%{transform:scale(.9)}50%{transform:scale(1.1) translateY(-4px)}100%{transform:scale(1)}}
@keyframes bd-sway{0%,100%{transform:rotate(-5deg)}50%{transform:rotate(6deg)}}
@keyframes bd-perk{0%{transform:scaleY(1)}60%{transform:scaleY(1.3) rotate(4deg)}100%{transform:scaleY(1.15)}}
@keyframes bd-mouth-in{from{transform:scale(.8)}to{transform:none}}
@keyframes bd-tear{0%{transform:translateY(0);opacity:0}15%{opacity:1}100%{transform:translateY(16px);opacity:0}}
@keyframes bd-throb{0%,100%{transform:scale(.9)}50%{transform:scale(1.15)}}
@keyframes bd-spark{0%{transform:scale(0) rotate(0);opacity:0}30%{opacity:1}100%{transform:scale(1.2) rotate(90deg);opacity:0}}
@keyframes bd-z{0%{opacity:0;transform:translate(0,6px)}35%{opacity:1}100%{opacity:0;transform:translate(5px,-9px)}}
@keyframes bd-umb{0%,100%{transform:rotate(-4deg)}50%{transform:rotate(4deg)}}
@media (prefers-reduced-motion:reduce){.bd *{animation:none!important;transition:none!important}}
`;
```

# APPENDIX B — URL vs search, display text, history cleaning (port to Kotlin exactly)

```ts
/** "https://www.Example.com/#top" → "example.com" */
export const normalizeUrl = (u: string) =>
  u
    .trim()
    .toLowerCase()
    .replace(/^https?:\/\//, "")
    .replace(/^www\./, "")
    .replace(/#.*$/, "")
    .replace(/\/+$/, "");

export const hostOf = (u: string) => normalizeUrl(u).split(/[/?#]/)[0] ?? "";

const safeDecode = (s: string) => {
  try {
    return decodeURI(s);
  } catch {
    return s;
  }
};

/** Is this input an address (not a search)? */
export function isUrlInput(raw: string) {
  const v = raw.trim();
  if (!v || /\s/.test(v)) return false;
  if (/^(https?:\/\/|about:|file:|chrome:)/i.test(v)) return true;
  if (/^localhost(:\d+)?([/?#]\S*)?$/i.test(v)) return true;
  if (/^\d{1,3}(\.\d{1,3}){3}(:\d+)?([/?#]\S*)?$/.test(v)) return true;
  return /^([a-z0-9-]+\.)+[a-z]{2,}(:\d+)?([/?#]\S*)?$/i.test(v);
}

/** Input → ready-to-load URL. Searches are encoded exactly once, never quoted. */
export function resolveInput(raw: string, engine: EngineName): { url: string; kind: "url" | "search" } {
  const v = raw.trim();
  if (isUrlInput(v)) return { url: /^[a-z]+:/i.test(v) ? v : `https://${v}`, kind: "url" };
  return { url: ENGINES[engine].url + encodeURIComponent(v), kind: "search" };
}

/** What the field shows for a page URL: the query on search pages, else the decoded URL. */
export function displayFromUrl(url: string) {
  try {
    const u = new URL(url);
    const host = u.hostname.replace(/^www\./, "");
    const param = /(^|\.)youtube\.com$/.test(host)
      ? "search_query"
      : /(^|\.)wikipedia\.org$/.test(host)
        ? "search"
        : /(^|\.)(google\.[a-z.]+|bing\.com|duckduckgo\.com|search\.brave\.com)$/.test(host)
          ? "q"
          : null;
    const q = param ? u.searchParams.get(param) : null;
    if (q) return q;
  } catch {
    /* not a full URL */
  }
  return safeDecode(url);
}

/** No blocked/error pages, no junk, no duplicates — newest first. */
export function cleanHistory(items: HistoryItem[]) {
  const seen = new Set<string>();
  const out: HistoryItem[] = [];
  [...items]
    .sort((a, b) => b.at - a.at)
    .forEach((h) => {
      if (h.blocked) return;
      if (/request blocked|blocked by|page not found|^err_|net::err/i.test(h.title)) return;
      if (/^search\s+["“”']?https?:/i.test(h.title)) return;
      if (/^about:blank/i.test(h.url)) return;
      const key = normalizeUrl(h.url);
      if (!key || seen.has(key)) return;
      seen.add(key);
      out.push(h);
    });
  return out;
}

export function addToHistory(list: HistoryItem[], item: Omit<HistoryItem, "at"> & { at?: number }) {
  return cleanHistory([{ ...item, at: item.at ?? Date.now() }, ...list]).slice(0, 200);
}
```

# APPENDIX C — Edge swipe back / forward (port the logic to `Modifier.pointerInput { awaitEachGesture { … } }` on the browser container; only start inside the 24dp edge so WebView horizontal scrolling still works)

```tsx
import { useEffect, useRef, useState } from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";
import { cn } from "../utils/cn";

const EDGE = 24; // px from the screen edge where a swipe can start
const TRIGGER = 90; // px of horizontal travel needed to navigate

/**
 * iOS-style edge swipe for back / forward (replaces the toolbar arrows).
 * Swipe right from the left edge = Back, swipe left from the right edge = Forward.
 * A small round chevron follows the finger and turns blue once it will trigger.
 */
export function EdgeSwipe({
  enabled,
  canBack,
  canFwd,
  onBack,
  onFwd,
}: {
  enabled: boolean;
  canBack: boolean;
  canFwd: boolean;
  onBack: () => void;
  onFwd: () => void;
}) {
  const [drag, setDrag] = useState<{ side: "left" | "right"; dx: number; y: number } | null>(null);
  const start = useRef<{ x: number; y: number; side: "left" | "right"; locked: boolean } | null>(null);
  const cbs = useRef({ canBack, canFwd, onBack, onFwd });
  cbs.current = { canBack, canFwd, onBack, onFwd };

  useEffect(() => {
    if (!enabled) return;
    const rtl = document.documentElement.dir === "rtl";

    const down = (e: PointerEvent) => {
      if (e.button !== 0) return;
      const target = e.target as HTMLElement;
      if (target.closest("button,a,input,textarea,select,[role=dialog],.cb-panel")) return;
      const w = window.innerWidth;
      const side = e.clientX <= EDGE ? "left" : e.clientX >= w - EDGE ? "right" : null;
      if (!side) return;
      // in RTL the meaning of the edges flips
      const goesBack = rtl ? side === "right" : side === "left";
      if (goesBack ? !cbs.current.canBack : !cbs.current.canFwd) return;
      start.current = { x: e.clientX, y: e.clientY, side, locked: false };
    };
    const move = (e: PointerEvent) => {
      const s = start.current;
      if (!s) return;
      const dx = e.clientX - s.x;
      const dy = e.clientY - s.y;
      if (!s.locked) {
        if (Math.abs(dy) > 14 && Math.abs(dy) > Math.abs(dx)) {
          start.current = null; // vertical scroll, not a swipe
          return;
        }
        if (Math.abs(dx) < 8) return;
        s.locked = true;
      }
      const inward = s.side === "left" ? Math.max(0, dx) : Math.max(0, -dx);
      setDrag({ side: s.side, dx: inward, y: e.clientY });
    };
    const up = () => {
      const s = start.current;
      start.current = null;
      setDrag((d) => {
        if (s && d && d.dx >= TRIGGER) {
          const goesBack = rtl ? s.side === "right" : s.side === "left";
          navigator.vibrate?.(10);
          window.setTimeout(() => (goesBack ? cbs.current.onBack() : cbs.current.onFwd()), 0);
        }
        return null;
      });
    };

    window.addEventListener("pointerdown", down, { passive: true });
    window.addEventListener("pointermove", move, { passive: true });
    window.addEventListener("pointerup", up);
    window.addEventListener("pointercancel", up);
    return () => {
      window.removeEventListener("pointerdown", down);
      window.removeEventListener("pointermove", move);
      window.removeEventListener("pointerup", up);
      window.removeEventListener("pointercancel", up);
    };
  }, [enabled]);

  if (!drag) return null;
  const progress = Math.min(1, drag.dx / TRIGGER);
  const ready = progress >= 1;
  const travel = Math.min(drag.dx, TRIGGER + 20) * 0.55;
  const isLeft = drag.side === "left";
  const Icon = isLeft ? ChevronLeft : ChevronRight;

  return (
    <div
      aria-hidden
      className={cn("edge-swipe fixed z-[60] grid place-items-center h-11 w-11 -mt-[22px] rounded-full pointer-events-none", ready && "edge-swipe-ready")}
      style={{
        top: Math.max(80, Math.min(window.innerHeight - 160, drag.y)),
        [isLeft ? "left" : "right"]: -44 + travel,
        opacity: 0.35 + progress * 0.65,
        transform: `scale(${0.8 + progress * 0.2})`,
      }}
    >
      <Icon size={24} strokeWidth={2.6} />
    </div>
  );
}
```

---

# END OF FILE

Add Compose + Compose Cupertino + Haze 2.0.1, build Part 0 (ApexTokens + theme), then Home, Toolbar and Search as Compose UI inside the real Fulguris app. Build, test and report honestly.

</USER_REQUEST>
<ADDITIONAL_METADATA>
The current local time is: 2026-10-28T10:22:24+01:00.
</ADDITIONAL_METADATA>