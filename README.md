# Apex

Apex is a fast, private Android web browser built around a floating tool bar, a
fully customisable home page and saveable tab sessions. It runs on phones, tablets
and Android TV, and drives cleanly from a gamepad or remote.

## Highlights

- **Floating tool bar** — a single pill with the site's domain, plus a configurable
  auto-hide timeout that gets out of the way on long reads.
- **Home you can rearrange** — pick the search engine, toggle and reorder the home
  sections, and pin favourites. See [docs/features/home-customise.md](docs/features/home-customise.md).
- **Focus spaces** — save the open tabs as a named space, restore or share it, and
  import one from a link (`apex://space/v1/...`). See [docs/features/focus-spaces.md](docs/features/focus-spaces.md).
- **Privacy controls** — built-in ad blocking, per-site settings, and a panic
  trigger (PanicKit-compatible) that wipes tabs, sessions and history — both kinds
  of destructive action ask for confirmation first.
- **TV and gamepad** — an on-screen cursor driven by the D-pad or a right stick,
  media keys routed to the page video, and LB/RB as a mouse wheel. See
  [docs/features/gamepad.md](docs/features/gamepad.md).
- **Performance profiles** and session restore, downloads, bookmarks and history,
  Material 3 theming with light and dark.

## Requirements

| | |
|---|---|
| Android | 11+ (minSdk 30), compileSdk/targetSdk 36 |
| Toolchain | JDK 17, Kotlin 2.2.20, Android Gradle Plugin 8.13 |
| Device tools | `adb` on `PATH` for the build/deploy/test scripts |

## Build and run

The scripts in `scripts/tools/` handle the build variant, APK path and device
selection, so there is nothing to remember:

```powershell
python scripts/tools/build.py                     # build the debug APK
python scripts/tools/install.py --build --all     # build, then install on every device
python scripts/tools/launch.py --restart --all    # force-stop and relaunch
```

They default to the `agent` publisher flavour's debug build
(`com.apex.browser.full.agent.debug`), which installs beside a normal build instead
of replacing it. Pass `--build-type agentRelease` for the release build of that
flavour.

Handy while working on device behaviour:

```powershell
python scripts/tools/ui.py state                  # address bar / focus / keyboard state
python scripts/tools/ui.py key 4                  # send a key code (4 = back)
python scripts/tools/capture.py --out shot.png    # screenshot
python scripts/tools/intent.py --data 'apex://space/v1/...'
```

## Tests

`scripts/tests/` is a device-driven suite: plain test functions written against a
small platform-neutral `Device` contract (`scripts/framework/`), with the
Android/adb implementation behind it. Every run is recorded per device model and
per configuration under `scripts/tests/results/`.

```powershell
python scripts/tests/run.py --device SERIAL               # fast smoke group
python scripts/tests/run.py --device SERIAL --group all   # the whole suite
python scripts/tests/run.py --device SERIAL --group toolbar-hide
python scripts/tests/run.py --list                       # every available test
```

Groups include `smoke`, `security`, `toolbar-hide`, `home-customise` and the TV
`cursor-*` families.

## Layout

```
app/                 the browser (Kotlin/Java, Hilt, RxJava, DataBinding)
  src/main/java/apex/browser/    Apex-specific UI, settings, ads, home
  src/main/java/fulguris/        browser core: activities, tabs, WebView, cursor
scripts/tools/       build, install, launch, intent, capture, ui, adb driver
scripts/framework/   platform-neutral device contract + Android implementation
scripts/tests/       device test suite and recorded results
docs/features/       behaviour notes for individual features
subs/                bundled UI libraries
```

## Documentation

Feature notes live in [`docs/features/`](docs/features/): the agent build, focus
spaces, home customisation, the tool bar auto-hide timeout, gamepad and TV input,
performance profiles, and the onboarding flow.

## License and notices

Apex builds on open-source components. Their license texts and copyright notices
are bundled with the app — see **Settings → About → Licenses** — and in the
`subs/*/LICENSE` files of the corresponding bundled libraries.
