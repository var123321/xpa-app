# Performance: profiles and blur

Two related pieces of work: shipping an ART baseline profile so the browser
starts and switches tabs faster on a real device, and not blurring when blur is
the wrong choice.

## 1. Baseline profile

### Where the app is now

`app/build.gradle` depends on `androidx.profileinstaller`. The library installs
a profile shipped in the APK (`assets/dexopt/baseline.prof`) the first time the
app runs on API 28+. **It does nothing until a profile file exists** — this
document is the missing half.

### Generating it (one-time, on a device)

The gradeable path is the standard AndroidX Baseline Profile Gradle plugin,
which needs a separate `:baselineprofile` test module. It is not checked in yet
because it has to be pointed at one app variant, and Apex has several
(`slionsFullAgent`, `slionsFull`, `fdroid`, `playstore`, …).

To add it:

1. Create `baselineprofile/build.gradle.kts` as a `com.android.test` module with
   `targetProjectPath = ":app"` and matching flavors for the variant you want to
   measure (the agent debug variant is `slions` / `full` / `agent`).
2. Apply the plugin to `:app` and add:

   ```groovy
   baselineProfile {
       // Only the agent debug variant is generated from for now.
       from(project(":baselineprofile"))
   }
   ```

3. Write a `BaselineProfileGenerator` macrobenchmark test that launches `MainActivity`,
   scrolls the home screen, opens the tab switcher and loads one page, then:

   ```powershell
   ./gradlew :baselineprofile:connectedSlionsFullAgentDebugAndroidTest
   ```

4. The plugin copies `app/src/<variant>/generated/baselineProfiles/baseline-prof.txt`
   into the APK. Rebuild, install, and the profile is installed on first run.

### What to expect

Cold start improvements from a baseline profile are typically in the 5–20% range;
they are not a rewrite of the browser. Measure before/after with
`adb shell am start -W -n <pkg>/apex.browser.activity.WebBrowserActivity`
(three runs cold, take the median) rather than trusting the number.

**Do not hand-write `baseline-prof.txt` here.** The release build runs R8, and a
hand-written profile only works with
`android.experimental.art-profile-r8-rewriting=true` and exact pre-obfuscation
method signatures. A generated profile is both more accurate and maintained by
the plugin.

## 2. Blur fallback

The floating tool bar, the search overlay, the tab switcher and the edge-swipe
chevron use Haze to blur the page behind them. A blur samples the WebView every
frame, which is one of the most expensive things this UI can do.

`app/src/main/java/apex/browser/ui/BlurSupport.kt` gates it:

* **API < 31** — `RenderEffect` does not exist, so the blur would degrade to a
  scrim while still costing an extra layer.
* **`ActivityManager.isLowRamDevice`** — 1–2 GB TV boxes and entry-level phones
  cannot afford a per-frame blur over a live page.

When blur is unavailable each call site draws its opaque/tinted fallback
(`colors.ds_bg_app`, `ApexTokens…ds_bg_surface` at 0.9 alpha, etc.) and the
difference is cosmetic. The result is cached per process — the API level and the
low-RAM flag never change at runtime.

To check the fallback on a fast device, temporarily return `false` from
`BlurSupport.isAvailable` and compare the screens; it should still look like a
deliberate surface, just without the frosted sample.

## 3. Other measured perf work

* Release build keeps `minifyEnabled` / `shrinkResources` on; the debug build does
  not, so **never judge startup or APK size from `agentDebug`**.
* `docs/features/toolbar-hide-timeout.md` covers the auto-hide timer, which was
  written so a busy page cannot keep the tool bar on screen (and burning
  layout passes) indefinitely.
