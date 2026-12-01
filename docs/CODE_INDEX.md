# Fulguris — app module code index

A map of the `app` module: every source file, what it is for, and where to look
when you need to change something. Generated from the source tree itself — see
[Regenerating this index](#regenerating-this-index).

Companion docs: [AGENTS.md](AGENTS.md) (build/device workflow and the on-device test
suite), plus the feature notes in `docs/features/` —
[agent-variant](docs/features/agent-variant.md),
[gamepad](docs/features/gamepad.md),
[remote](docs/features/remote.md),
[toolbar-hide-timeout](docs/features/toolbar-hide-timeout.md).

---

## 1. At a glance

| | |
|---|---|
| What it is | Fulguris — a privacy-oriented Android web browser (a maintained fork of Apex/Lightning, itself derived from YuzuBrowser) |
| Language | Kotlin (primary) + a little Java; Gradle build |
| Namespace | `apex.browser` |
| Source files | 414 total — 399 Kotlin, 15 Java |
| Lines of source | 61,384 |
| Main source set | 377 files in `app/src/main/java` |
| Unit tests | 29 files in `app/src/test` |
| DI | Dagger/Hilt (`kapt`) |
| Reactive | RxJava 2 (`rxandroid`, `rxkotlin`) |
| UI binding | View/Data Binding (`dataBinding = true`); no Compose |
| WebView glue | `androidx.webkit`, custom `WebViewEx` + clients |
| Java/Kotlin target | Java 17, core-library desugaring on |

The largest files are also the most central — expect to spend most of your time
there:

| File | Lines | Role |
|---|---|---|
| [`apex/browser/activity/WebBrowserActivity.kt`](app/src/main/java/apex/browser/activity/WebBrowserActivity.kt) | 6,827 | Abstract @AndroidEntryPoint base Activity for Main/Incognito: tabs, toolbar, drawers, menus, fullscreen video, downloads and TV cursor wiring. |
| [`apex/browser/settings/fragment/DownloadsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/DownloadsFragment.kt) | 1,873 | Hilt PreferenceFragmentCompat listing DownloadManager downloads with progress and per-item actions: open, share, redownload, remove, delete file, clean or clear all. |
| [`apex/browser/view/WebPageTab.kt`](app/src/main/java/apex/browser/view/WebPageTab.kt) | 1,658 | Per-tab object owning a WebViewEx: creation and settings, dark/desktop mode, find-in-page, navigation and long-press handling. |
| [`apex/browser/view/WebPageClient.kt`](app/src/main/java/apex/browser/view/WebPageClient.kt) | 1,321 | WebViewClient: page lifecycle callbacks, ad-blocking request interception, SSL/error handling, URL-override app launch, userscript install. |
| [`apex/browser/search/SearchOverlayController.kt`](app/src/main/java/apex/browser/search/SearchOverlayController.kt) | 1,175 | Controller that inflates and drives the full-screen search overlay: local suggestions, engine chips, favicons and navigate/fill/dismiss callbacks. |
| [`apex/browser/cursor/CursorController.kt`](app/src/main/java/apex/browser/cursor/CursorController.kt) | 1,167 | Framework-free controller owning the on-screen cursor: position/velocity, Choreographer move loop, synthetic hover/click/wheel/long-press dispatch. |
| [`apex/browser/browser/TabsManager.kt`](app/src/main/java/apex/browser/browser/TabsManager.kt) | 1,063 | Singleton holding all WebPageTabs, handling their creation, deletion, switching and session save/restore. |
| [`apex/browser/settings/fragment/GeneralSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/GeneralSettingsFragment.kt) | 747 | PreferenceFragmentCompat screen wiring the general settings: search engine, homepage, user agent, downloads, text encoding and network engine. |

---

## 2. Build layout & variants

`settings.gradle` includes three Gradle projects: `:app` plus two submodules under
`subs/` — `:Preference` (the fork of the AndroidX preference library that the
settings UI is built on) and `:AppIntro`.

The app declares **three flavour dimensions**, so a variant is
`<BRAND><VERSION><PUBLISHER><BuildType>` (e.g. `slionsFullAgentDebug`):

| Dimension | Flavours | Notes |
|---|---|---|
| `BRAND` | `slions` (default) | `applicationId com.apex.browser` |
| `VERSION` | `full` (default), `base` | `full` adds `.full` to the application id; `base` adds no suffix. `lite` is commented out |
| `PUBLISHER` | `download` (default), `playstore`, `fdroid`, `agent`, `undef` | Each adds its own id suffix; `download`/`playstore` are the only ones that pull in Firebase; `agent` is the AI-testing variant |

`variantFilter` removes the invalid `slions`+`base` and `slions`+`undef` combinations.
The IDE default variant is `slionsFullDownloadDebug`; the automation scripts build
`slionsFullAgentDebug` (see [docs/features/agent-variant.md](docs/features/agent-variant.md)).

Per-flavour source sets, each overriding a handful of files. Every flavour defines its
own `SponsorshipSettingsFragment` and its own `Firebase` helper, so the same simple
name resolves differently per variant:

| Source set | File | Purpose |
|---|---|---|
| `app/src/agent/` | [`Firebase.kt`](app/src/agent/java/fulguris/Firebase.kt) | Top-level no-op Firebase stubs for the agent flavour, so WebBrowserActivity compiles without the Firebase SDK. |
| `app/src/agent/` | [`SponsorshipSettingsFragment.kt`](app/src/agent/java/fulguris/settings/fragment/SponsorshipSettingsFragment.kt) | PreferenceFragment for the agent flavour that delegates to RedirectSponsorshipSettingsFragment, sending users to the Play Store to sponsor. |
| `app/src/download/` | [`Firebase.kt`](app/src/download/java/fulguris/Firebase.kt) | Top-level extension-free helpers forwarding analytics and Crashlytics collection toggles to the real Firebase SDK singletons. |
| `app/src/download/` | [`SponsorshipSettingsFragment.kt`](app/src/download/java/fulguris/settings/fragment/SponsorshipSettingsFragment.kt) | PreferenceFragment for the download flavour that delegates to RedirectSponsorshipSettingsFragment, redirecting users to Google Play. |
| `app/src/fdroid/` | [`Firebase.kt`](app/src/fdroid/java/acr/browser/lightning/Firebase.kt) | Top-level no-op Firebase stubs for the fdroid flavour so callers compile without the Firebase SDK. |
| `app/src/fdroid/` | [`SponsorshipSettingsFragment.kt`](app/src/fdroid/java/acr/browser/lightning/settings/fragment/SponsorshipSettingsFragment.kt) | PreferenceFragment for the fdroid flavour that delegates to RedirectSponsorshipSettingsFragment, redirecting users to Google Play. |
| `app/src/playstore/` | [`Firebase.kt`](app/src/playstore/java/fulguris/Firebase.kt) | Top-level helpers forwarding analytics and Crashlytics collection toggles to the real Firebase SDK singletons. |
| `app/src/playstore/` | [`SponsorshipSettingsFragment.kt`](app/src/playstore/java/fulguris/settings/fragment/SponsorshipSettingsFragment.kt) | Hilt-injected preference screen managing Google Play in-app subscriptions via BillingClient and persisting the sponsorship entitlement. |

The build also declares two generated-code paths: `LocaleList.java` is generated at
configure time from the `values-*` resource dirs (feeding the in-app locale switcher),
and Mezzanine (`com.anthonycr.plugins.mezzanine`) compiles the listed
`src/main/js/*.js` and `src/main/html/*.html` assets into Java constants — so those
files are real source, not packaging leftovers.

---

## 3. Entry points (AndroidManifest)

Application class: `apex.browser.App`

| Component | Kind | Exported | Launched by / intent |
|---|---|---|---|
| `apex.browser.activity.SplashActivity` | activity | true | `MAIN` / launcher |
| `apex.browser.activity.OnboardingActivity` | activity | false | *started programmatically* |
| `apex.browser.activity.MainActivity` | activity | true | `PROCESS_TEXT`, `SEND`, `VIEW`, `WEB_SEARCH`, `TRIGGER` |
| `apex.browser.activity.IncognitoActivity` | activity | true | `MAIN`, `PROCESS_TEXT`, `SEND`, `VIEW`, `WEB_SEARCH`, `TRIGGER` / launcher |
| `apex.browser.activity.SelectBrowserActivity` | activity | true | `VIEW` |
| `apex.browser.activity.SelectOtherBrowserActivity` | activity | false | *started programmatically* |
| `apex.browser.activity.IntroActivity` | activity | false | *started programmatically* |
| `apex.browser.activity.SettingsActivity` | activity | true | `APPLICATION_PREFERENCES`, `SETTINGS` |
| `apex.browser.activity.CodeEditorActivity` | activity | false | *started programmatically* |
| `apex.browser.activity.ReadingActivity` | activity | false | `READING` |
| `apex.browser.alias.default.BrowserActivity` | activity-alias | true | `VIEW` |
| `apex.browser.alias.default.IncognitoActivity` | activity-alias | true | `VIEW` |
| `androidx.core.content.FileProvider` | provider | false | *started programmatically* |

Permissions requested: `INTERNET`, `VIBRATE`, `POST_NOTIFICATIONS`, `WRITE_EXTERNAL_STORAGE`, `READ_EXTERNAL_STORAGE`, `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION`, `ACCESS_NETWORK_STATE`, `INSTALL_SHORTCUT`, `RECORD_AUDIO`, `CAMERA`, `MODIFY_AUDIO_SETTINGS`, `REQUEST_INSTALL_PACKAGES`.

---

## 4. Architecture on one page

Fulguris is a classic single-activity-ish Android browser: an Activity hosts a
`ViewPager` of tabs, each tab is a `WebView` plus two WebView clients, and every
piece of browser state (tabs, history, bookmarks, downloads, ad-block rules) lives
in a Room database or SharedPreferences behind a small repository/singleton.

```text
Startup
  SplashActivity ─▶ OnboardingActivity (first run only) ─▶ MainActivity / IncognitoActivity
                                                            (incognito gets its own :incognito process)

Activity hierarchy
  LocaleAwareActivity ─▶ ThemedActivity ─▶ ThemedBrowserActivity ─▶ WebBrowserActivity
                                                                     ├── MainActivity
                                                                     └── IncognitoActivity
  WebBrowserActivity is the 6.8k-line core: wiring, input dispatch, menus, tabs, insets, intents.

Per tab (created and owned by TabsManager)
  WebPageTab ──┬── WebPageClient        WebViewClient:   navigation, SSL, ad-block, userscripts
               ├── WebPageChromeClient  WebChromeClient: progress, JS dialogs, fullscreen, permissions
               ├── WebViewEx            WebView subclass: JS bridges for blob download + nested scroll
               └── TabInitializer       what a fresh tab loads (URL / home / bookmarks / session bundle)

UI surfaces driven by WebBrowserActivity
  MenuPopupWindow · SearchOverlayController · tab drawers/desktop strip · BookmarksDrawerView · CursorController

Data and services
  Room (AppDatabase) ─ History / Bookmark / Download / UserRules repositories
  UserPreferences + DomainPreferences + the per-configuration flavours ─ the settings surface
  AppModule (Hilt) ─ OkHttp + Volley clients;  AbpBlockerManager ─ the ABP filter pipeline
  Hilt modules in apex.browser.di · RxJava for async · the App class holds process-wide state
```

**Layering rules worth knowing** (the codebase is not strictly layered, but these hold):

- A `WebPageTab` never touches the toolbar directly — it reports through
  `WebPageHeader` (favicon + title + progress), which adapters observe.
- Preferences are always reached through `UserPreferences` / `DomainPreferences`,
  never by reading SharedPreferences at a call site.
- The cursor package (`apex.browser.cursor`) is deliberately decoupled from
  `WebBrowserActivity`: it only sees a `CursorView`, a `() -> View?` target provider,
  a `CursorSettings` and a toggle callback.
- Android TV vs phone differences are runtime checks (`isLeanback`, connected input
  devices) rather than separate source sets.

---

## 5. Package index

Every file in `app/src/main/java`, grouped by area, then by package. "Symbols" lists
the top-level declarations; the purpose line is taken from the file's own KDoc where
it has one, otherwise from a read of the code.

Contents:

- [App shell & entry points](#app-shell--entry-points) — 34 files in 3 packages
- [Browser core](#browser-core) — 62 files in 12 packages
- [Data & persistence](#data--persistence) — 23 files in 8 packages
- [Settings & preferences](#settings--preferences) — 55 files in 4 packages
- [Search & suggestions](#search--suggestions) — 43 files in 3 packages
- [Ad blocking](#ad-blocking) — 51 files in 11 packages
- [Content features](#content-features) — 25 files in 12 packages
- [Platform & services](#platform--services) — 22 files in 8 packages
- [Dependency injection](#dependency-injection) — 4 files in 1 packages
- [Dialogs & UI utilities](#dialogs--ui-utilities) — 5 files in 1 packages
- [Utilities](#utilities) — 50 files in 2 packages
- [Vendored & compatibility](#vendored--compatibility) — 3 files in 2 packages

### App shell & entry points

*Process entry, application object, activities and fragments.*

#### `apex.browser`

| File | Symbols | Purpose |
|---|---|---|
| [`AccentTheme.kt`](app/src/main/java/apex/browser/AccentTheme.kt) | `AccentTheme` | Enum of the selectable accent themes, each carrying its IntEnum value used by preferences. |
| [`App.kt`](app/src/main/java/apex/browser/App.kt) | `App`, `app` | Hilt @HiltAndroidApp Application: DI entry point, global app/activity state, Timber setup, crash handler, locale and incognito-process setup. *(main entry point; exposes the global `app` and `resumedActivity` singletons)* |
| [`AppTheme.kt`](app/src/main/java/apex/browser/AppTheme.kt) | `AppTheme` | Enum of native app themes plus a helper mapping a homepage zine theme name onto DARK/LIGHT/DEFAULT. |
| [`Capabilities.kt`](app/src/main/java/apex/browser/Capabilities.kt) | `Capabilities`, `isSupported` | Enum of API-level-dependent features with an `isSupported` extension property gating them by Build.VERSION.SDK_INT. |
| [`Component.kt`](app/src/main/java/apex/browser/Component.kt) | `Component` | Base class for components exposing pre-built main-thread and IO coroutine scopes and acting as a DefaultLifecycleObserver. *(CloseableCoroutineScope helper and the ViewModel inheritance are commented out)* |
| [`Entitlement.kt`](app/src/main/java/apex/browser/Entitlement.kt) | `Entitlement` | Static helper mapping a Sponsorship level to the maximum number of open tabs allowed. |
| [`ForwardingListener.kt`](app/src/main/java/apex/browser/ForwardingListener.kt) | `ForwardingListener` | AOSP/appcompat abstract OnTouchListener that forwards touch events to a ShowableListMenu after a long press (drag-to-open popup). *(legacy/unused: no references outside this file)* |
| [`Publisher.kt`](app/src/main/java/apex/browser/Publisher.kt) | `Publisher` | Enum of build-config publishers (download, playstore, fdroid) carrying the flavor string used by BuildConfig. |
| [`Sponsorship.kt`](app/src/main/java/apex/browser/Sponsorship.kt) | `Sponsorship` | Enum of sponsorship levels as IntEnum values, declared in the root package so BuildConfig can reference it. |
| [`TimberLevelTree.kt`](app/src/main/java/apex/browser/TimberLevelTree.kt) | `TimberLevelTree` | Timber.DebugTree subclass that only logs messages at or above a configured priority level. |
| [`Variant.kt`](app/src/main/java/apex/browser/Variant.kt) | `Variant` | Object of build-flavor predicates (isFdroid, isDownload, isPlayStore, isDebug, isFullVersion, isSlions) over BuildConfig. |

#### `apex.browser.activity`

| File | Symbols | Purpose |
|---|---|---|
| [`CodeEditorActivity.kt`](app/src/main/java/apex/browser/activity/CodeEditorActivity.kt) | `CodeEditorActivity` | Activity showing a userscript's JavaScript read-only in a Sora code editor with TextMate syntax highlighting. *(Injects UserScriptManager; falls back to a hard-coded EditorColorScheme when TextMate setup fails)* |
| [`IncognitoActivity.kt`](app/src/main/java/apex/browser/activity/IncognitoActivity.kt) | `IncognitoActivity` | Private-browsing Activity subclass forcing BLACK/PINK theme, FLAG_SECURE and no history writes. *(createIntent() adds FLAG_ACTIVITY_REORDER_TO_FRONT)* |
| [`IntroActivity.kt`](app/src/main/java/apex/browser/activity/IntroActivity.kt) | `IntroActivity` | AppIntro2-based feature tour Activity adding welcome, terms, telemetry, ad-blocker and permission slides. *(Mixes AppIntro slides with its own fragment-based slides, lightning-bolt animation and D-pad key handling)* |
| [`LocaleAwareActivity.kt`](app/src/main/java/apex/browser/activity/LocaleAwareActivity.kt) | `LocaleAwareActivity`, `setLayoutDirection` | Abstract base Activity applying the user-selected locale and RTL/LTR layout direction, with onLocaleChanged hook. *(Obtains UserPreferences early via a Hilt EntryPointAccessors entry point, before onCreate injection)* |
| [`MainActivity.kt`](app/src/main/java/apex/browser/activity/MainActivity.kt) | `MainActivity` | Main browser Activity subclass for normal mode: cookie preferences, history writes and panic-clean intent. *(Ctrl+Shift+P opens a new private window)* |
| [`OnboardingActivity.kt`](app/src/main/java/apex/browser/activity/OnboardingActivity.kt) | `OnboardingActivity`, `Bridge` | Activity hosting the fullscreen onboarding.html first-run setup WebView with a JavaScript bridge back to prefs. *(Hands off to MainActivity with CLEAR_TASK; back press is treated as "maybe later")* |
| [`ReadingActivity.kt`](app/src/main/java/apex/browser/activity/ReadingActivity.kt) | `ReadingActivity`, `launch`, `getTextSize` | Reader-mode Activity extracting article text with Readability4J/Jsoup and reading it aloud via TextToSpeech. *(Has an internal AsyncTask for page fetch plus TTS and text-size menu actions)* |
| [`SelectBrowserActivity.kt`](app/src/main/java/apex/browser/activity/SelectBrowserActivity.kt) | `SelectBrowserActivity` | Transparent Activity showing the browser chooser dialog for a VIEW intent and forwarding it to the pick, this app included. *(Includes MainActivity/IncognitoActivity (excludeThisApp = false); linked from the system's default-browser flow)* |
| [`SelectOtherBrowserActivity.kt`](app/src/main/java/apex/browser/activity/SelectOtherBrowserActivity.kt) | `SelectOtherBrowserActivity` | Transparent Activity showing the browser chooser dialog limited to external browsers and forwarding the URL to the pick. *(Not exported; exists because SelectBrowserActivity could not exclude this app via intent extras)* |
| [`SettingsActivity.kt`](app/src/main/java/apex/browser/activity/SettingsActivity.kt) | `SettingsActivity`, `FRAGMENT_CLASS_NAME`, `updateTitleOnLayout` | Single/dual-pane settings Activity hosting ResponsiveSettingsFragment and keeping the toolbar title in sync. *(dispatchGenericMotionEvent intentionally drops joystick motion so D-pad keys reach the panes on TV)* |
| [`SplashActivity.kt`](app/src/main/java/apex/browser/activity/SplashActivity.kt) | `SplashActivity` | Launcher Activity that optionally installs the SplashScreen API then routes to OnboardingActivity or MainActivity. *(Main entry point of the app; splash API is skipped below Android 13)* |
| [`ThemedActivity.kt`](app/src/main/java/apex/browser/activity/ThemedActivity.kt) | `ThemedActivity`, `restart`, `resetPreferences` | Abstract Activity applying the user's AppTheme before onCreate plus task-description icon and status-bar colour. *(Also syncs AppCompat night mode with the dark zine homepage theme when on DEFAULT)* |
| [`ThemedBrowserActivity.kt`](app/src/main/java/apex/browser/activity/ThemedBrowserActivity.kt) | `ThemedBrowserActivity` | Abstract browser-Activity layer restarting itself on theme/accent changes and mapping AccentTheme to style resources. *(Deferred onWindowVisibleToUserAfterResume callback fired from onWindowFocusChanged)* |
| [`ThemedSettingsActivity.kt`](app/src/main/java/apex/browser/activity/ThemedSettingsActivity.kt) | `ThemedSettingsActivity` | Abstract settings Activity painting window/status/nav bars from the settingsBackground attr and recreating on theme change. *(Recolors status-bar icons for the settings palette, including the black-status-bar preference)* |
| [`WebBrowserActivity.kt`](app/src/main/java/apex/browser/activity/WebBrowserActivity.kt) | `WebBrowserActivity` | Abstract @AndroidEntryPoint base Activity for Main/Incognito: tabs, toolbar, drawers, menus, fullscreen video, downloads and TV cursor wiring. *(~6,800-line god Activity, the app's main UI entry point (subclassed by MainActivity and IncognitoActivity); owns dispatchKeyEvent so it is on the input hot path)* |
| [`WebBrowserActivityInsets.kt`](app/src/main/java/apex/browser/activity/WebBrowserActivityInsets.kt) | `applyWindowInsets` | WebBrowserActivity extension applying window insets: cutout mode plus root, UI-layout, drawer and toolbar margins from system bars, gestures and IME. *(Guarded by configPrefs.useCutoutArea; cutout mode only settable before API 35)* |
| [`WebBrowserActivityNewIntent.kt`](app/src/main/java/apex/browser/activity/WebBrowserActivityNewIntent.kt) | `doOnNewIntent`, `extractSearchFromIntent` | WebBrowserActivity intent extensions: derive a URL or search from incoming intents and route it per domain settings (new tab, incognito, block, ask). *(doOnNewIntent is the shared new-intent entry point; also handles INTENT_OPEN_CONFIGURATION)* |

#### `apex.browser.fragment`

| File | Symbols | Purpose |
|---|---|---|
| [`AcceptTermsPreferenceFragment.kt`](app/src/main/java/apex/browser/fragment/AcceptTermsPreferenceFragment.kt) | `AcceptTermsPreferenceFragment` | PreferenceFragmentCompat showing the accept-terms/privacy preference page that auto-advances the intro slide and re-asserts TV focus. *(Used by the IntroActivity onboarding slide of the same name)* |
| [`AcceptTermsSlideFragment.kt`](app/src/main/java/apex/browser/fragment/AcceptTermsSlideFragment.kt) | `AcceptTermsSlideFragment` | AppIntro Fragment slide hosting AcceptTermsPreferenceFragment, with SlidePolicy gating, background color and system-bar insets. *(isPolicyRespected always sets userPreferences.acceptTerms = true, so it never blocks)* |
| [`AdBlockerPreferenceFragment.kt`](app/src/main/java/apex/browser/fragment/AdBlockerPreferenceFragment.kt) | `AdBlockerPreferenceFragment` | PreferenceFragmentCompat rendering the ad-blocker onboarding preference page for the intro slide. *(Its auto-advance-on-enable logic is commented out; the listener only returns true)* |
| [`AdBlockerSlideFragment.kt`](app/src/main/java/apex/browser/fragment/AdBlockerSlideFragment.kt) | `AdBlockerSlideFragment` | AppIntro Fragment slide hosting AdBlockerPreferenceFragment with background color and system-bar inset handling. |
| [`TelemetryPreferenceFragment.kt`](app/src/main/java/apex/browser/fragment/TelemetryPreferenceFragment.kt) | `TelemetryPreferenceFragment` | Hilt PreferenceFragmentCompat exposing the telemetry (crash report and analytics) toggles in the intro flow. |
| [`TelemetrySlideFragment.kt`](app/src/main/java/apex/browser/fragment/TelemetrySlideFragment.kt) | `TelemetrySlideFragment` | AppIntro Fragment slide hosting the telemetry preference page, providing its background color and system-bar insets. |

### Browser core

*The tab/WebView engine, its UI surfaces and input handling.*

#### `apex.browser.animation`

| File | Symbols | Purpose |
|---|---|---|
| [`AnimationUtils.kt`](app/src/main/java/apex/browser/animation/AnimationUtils.kt) | `AnimationUtils` | Object with view animation helpers, mainly a 300 ms ImageView Y-flip that swaps the drawable at the halfway point. |

#### `apex.browser.browser`

| File | Symbols | Purpose |
|---|---|---|
| [`BookmarksView.kt`](app/src/main/java/apex/browser/browser/BookmarksView.kt) | `BookmarksView` | View callback interface listing the bookmark-screen events (navigate back, URL updated, bookmark deleted) an Activity implements. |
| [`JavaScriptChoice.kt`](app/src/main/java/apex/browser/browser/JavaScriptChoice.kt) | `JavaScriptChoice` | IntEnum of the Block JavaScript modes (none, whitelist, blacklist) persisted in preferences. |
| [`MenuConfiguration.kt`](app/src/main/java/apex/browser/browser/MenuConfiguration.kt) | `MenuConfiguration`, `MenuItemConfig` | Persists the user's menu layout in SharedPreferences as a delimited ITEM_ID:MENU_TYPE:ORDER string, with load/save/clear/has helpers. |
| [`MenuItem.kt`](app/src/main/java/apex/browser/browser/MenuItem.kt) | `MenuItem` | Data class describing one menu entry: id, label/icon/view resource ids, allowed menus, hideability and default/preferred menu. |
| [`MenuItemId.kt`](app/src/main/java/apex/browser/browser/MenuItemId.kt) | `MenuItemId` | Enum of every menu action identifier (main menu and tab menu items), whose names are persisted in SharedPreferences. |
| [`MenuItems.kt`](app/src/main/java/apex/browser/browser/MenuItems.kt) | `MenuItems` | Registry object mapping each MenuItemId to its MenuItem metadata, exposing lookup plus the default main-menu and tab-menu lists. *(Single place to register a new menu item; file header documents the full 8-step add-an-item procedure)* |
| [`MenuPopupWindow.kt`](app/src/main/java/apex/browser/browser/MenuPopupWindow.kt) | `MenuPopupWindow` | PopupWindow subclass rendering the custom main/tab menu, applying per-item visibility, special rules and badges from saved configuration. *(Hot path for all menu UI; obtains BookmarkRepository/UserPreferences/AbpUserRules via a Hilt EntryPoint since it is not itself injected)* |
| [`MenuType.kt`](app/src/main/java/apex/browser/browser/MenuType.kt) | `MenuType` | Enum of the menu targets a menu item can belong to: MainMenu, TabMenu, HiddenMenu (user-hidden) and FullMenu. *(Enum names are persisted in SharedPreferences; renaming resets menus to default)* |
| [`RecentTabsModel.kt`](app/src/main/java/apex/browser/browser/RecentTabsModel.kt) | `RecentTabsModel` | Stack-backed model of recently closed tabs as Bundles, supporting push and LIFO pop of the last closed tab. |
| [`SessionsManager.kt`](app/src/main/java/apex/browser/browser/SessionsManager.kt) | `SessionsManager` | Hilt @Singleton managing session persistence on disk (load, recover, save, rename, delete, current-session selection) independently of TabsManager. *(Loads sessions eagerly in init and keeps an in-memory cache as the single source of truth; reachable from system settings without the app running)* |
| [`SuggestionNumChoice.kt`](app/src/main/java/apex/browser/browser/SuggestionNumChoice.kt) | `SuggestionNumChoice` | IntEnum of the selectable number of URL/search suggestions to show (two through ten), persisted as a preference. |
| [`TabModel.kt`](app/src/main/java/apex/browser/browser/TabModel.kt) | `TabModel`, `TabModelFromBundle`, `RecoveredTabModel` | Tab persistence model serializing url/title/modes/favicon/search state to a Bundle, plus defensive and minimal recovery factories for WebView upgrades. *(TabModelFromBundle uses safe bundle extraction; RecoveredTabModel keeps only url/title when deserialization fails)* |
| [`TabsManager.kt`](app/src/main/java/apex/browser/browser/TabsManager.kt) | `TabsManager` | Singleton holding all WebPageTabs, handling their creation, deletion, switching and session save/restore. *(Central tab and session state for the whole browser; Hilt @Singleton, also drives initialization listeners)* |
| [`TabsView.kt`](app/src/main/java/apex/browser/browser/TabsView.kt) | `TabsView` | Interface used to notify a tab list view that tabs were added, removed, changed or first initialized. |
| [`WebBrowser.kt`](app/src/main/java/apex/browser/browser/WebBrowser.kt) | `WebBrowser` | UI callback interface implemented by the browser activity: tab views, toolbars, history, dialogs, file chooser, fullscreen. *(Wide controller contract; most members are no-op defaults or heavy UI hooks)* |

#### `apex.browser.browser.bookmarks`

| File | Symbols | Purpose |
|---|---|---|
| [`BookmarkUiModel.kt`](app/src/main/java/apex/browser/browser/bookmarks/BookmarkUiModel.kt) | `BookmarkUiModel` | Mutable UI model tracking which bookmark folder is currently shown, with a root-folder check. |
| [`BookmarkViewHolder.kt`](app/src/main/java/apex/browser/browser/bookmarks/BookmarkViewHolder.kt) | `BookmarkViewHolder` | RecyclerView ViewHolder for one bookmark row, wiring open/edit clicks and card drag state. |
| [`BookmarksAdapter.kt`](app/src/main/java/apex/browser/browser/bookmarks/BookmarksAdapter.kt) | `BookmarksAdapter` | RxJava-backed RecyclerView adapter listing bookmarks with DiffUtil updates, async favicons and drag reordering. *(Reordering rewrites every bookmark's position in the DB; onItemDismiss is an empty no-op)* |
| [`BookmarksDrawerView.kt`](app/src/main/java/apex/browser/browser/bookmarks/BookmarksDrawerView.kt) | `BookmarksDrawerView` | LinearLayout view (Hilt @AndroidEntryPoint, BookmarksView) showing the bookmarks list with folder navigation and drag & drop. *(Casts its Context to WebBrowser in init, so it must be inflated inside the browser activity)* |
| [`BookmarksViewModel.kt`](app/src/main/java/apex/browser/browser/bookmarks/BookmarksViewModel.kt) | `BookmarksViewModel` | Data class pairing a Bookmark with its optional cached icon bitmap for the bookmarks list. |

#### `apex.browser.browser.cleanup`

| File | Symbols | Purpose |
|---|---|---|
| [`BasicIncognitoExitCleanup.kt`](app/src/main/java/apex/browser/browser/cleanup/BasicIncognitoExitCleanup.kt) | `BasicIncognitoExitCleanup` | ExitCleanup for pre-API-28 incognito close that only clears WebView storage. |
| [`DelegatingExitCleanup.kt`](app/src/main/java/apex/browser/browser/cleanup/DelegatingExitCleanup.kt) | `DelegatingExitCleanup` | ExitCleanup that picks normal, enhanced or basic cleanup at runtime from the activity type and API support. |
| [`EnhancedIncognitoExitCleanup.kt`](app/src/main/java/apex/browser/browser/cleanup/EnhancedIncognitoExitCleanup.kt) | `EnhancedIncognitoExitCleanup` | ExitCleanup for API 28+ incognito exit that clears cache, cookies and web storage. |
| [`ExitCleanup.kt`](app/src/main/java/apex/browser/browser/cleanup/ExitCleanup.kt) | `ExitCleanup` | Interface for the cleanup command run as a browser instance shuts down, such as incognito close or clear-on-exit. |
| [`NormalExitCleanup.kt`](app/src/main/java/apex/browser/browser/cleanup/NormalExitCleanup.kt) | `NormalExitCleanup` | ExitCleanup for the main process driven by the user's clear cache/history/cookies/web-storage-on-exit preferences. |

#### `apex.browser.browser.sessions`

| File | Symbols | Purpose |
|---|---|---|
| [`SessionViewHolder.kt`](app/src/main/java/apex/browser/browser/sessions/SessionViewHolder.kt) | `SessionViewHolder` | RecyclerView ViewHolder for one session row, handling switch, rename, delete dialogs and drag state. *(Casts its context to WebBrowserActivity to refresh the sessions menu)* |
| [`SessionsAdapter.kt`](app/src/main/java/apex/browser/browser/sessions/SessionsAdapter.kt) | `SessionsAdapter`, `SessionsDiffCallback` | RecyclerView.Adapter listing saved sessions, with edit-mode toggling, drag-and-drop reordering and a DiffUtil callback for list updates. *(Declares two classes (adapter + diff callback); session list is deep-copied on showSessions for diffing)* |
| [`SessionsPopupWindow.kt`](app/src/main/java/apex/browser/browser/sessions/SessionsPopupWindow.kt) | `SessionsPopupWindow` | PopupWindow subclass showing the session switcher, with new/save-as session dialogs, edit-mode toggle and positioning by tab-bar config. *(Hosts the session RecyclerView; class KDoc flags PopupWindow as buggy/resource hungry with a TODO to move to ListPopupWindow)* |

#### `apex.browser.browser.tabs`

| File | Symbols | Purpose |
|---|---|---|
| [`TabViewHolder.kt`](app/src/main/java/apex/browser/browser/tabs/TabViewHolder.kt) | `TabViewHolder` | RecyclerView.ViewHolder for a single tab item shared by the horizontal and vertical tab lists, forwarding click and drag events. *(activeTag/indexText views are nullable: present only in the vertical drawer item layout)* |
| [`TabViewState.kt`](app/src/main/java/apex/browser/browser/tabs/TabViewState.kt) | `TabViewState`, `asTabViewState`, `createDefaultBitmap` | Immutable data class snapshot of a tab (id, title, favicon, foreground, theme color, frozen) plus the WebPageTab.asTabViewState converter. *(createDefaultBitmap logs a warning because it should ideally never be called)* |
| [`TabViewStateDiffCallback.kt`](app/src/main/java/apex/browser/browser/tabs/TabViewStateDiffCallback.kt) | `TabViewStateDiffCallback` | DiffUtil.Callback comparing tab lists by id and content so RecyclerView animates tab insert/remove/move updates. |
| [`TabsAdapter.kt`](app/src/main/java/apex/browser/browser/tabs/TabsAdapter.kt) | `TabsAdapter` | Abstract RecyclerView.Adapter base for tab adapters, holding the tab list and implementing diff-based showTabs plus drag-drop/swipe callbacks. *(Drag reorder swaps both the local list and the tab model's allTabs; swipe dismiss closes the tab)* |
| [`TabsDesktopAdapter.kt`](app/src/main/java/apex/browser/browser/tabs/TabsDesktopAdapter.kt) | `TabsDesktopAdapter` | RecyclerView.Adapter for horizontal desktop-style tab chips, binding title, favicon and Hatch card appearance (cream/graphite surface, mint 2dp ring + bold ink for the foreground tab, italic/muted for frozen). |
| [`TabsDesktopView.kt`](app/src/main/java/apex/browser/browser/tabs/TabsDesktopView.kt) | `TabsDesktopView` | ConstraintLayout TabsView implementation hosting the horizontal tab shelf with drag-and-drop, a styled tab-action card (shown only when the strip is ≥600dp wide) and tab action button enablement. *(Notifies on tabChanged inside a try/catch because notifyItemChanged sometimes throws IllegalStateException)* |
| [`TabsDrawerAdapter.kt`](app/src/main/java/apex/browser/browser/tabs/TabsDrawerAdapter.kt) | `TabsDrawerAdapter` | RecyclerView.Adapter for vertical mobile-style tabs, binding title, position label, favicon and foreground/frozen card styling. *(Contains Hatch design styling: tab_surface/tab_primary ring, fixed 64dp card height, mint ACTIVE tag; foreground bind also calls changeToolbarBackground)* |
| [`TabsDrawerView.kt`](app/src/main/java/apex/browser/browser/tabs/TabsDrawerView.kt) | `TabsDrawerView` | LinearLayout TabsView implementation hosting the vertical tab RecyclerView with drag-drop reorder, reverse layout and tab action buttons. *(displayTabs() is called very often (KDoc TODO); uses fixScrollBug workaround for bottom toolbars)* |

#### `apex.browser.cursor`

| File | Symbols | Purpose |
|---|---|---|
| [`CursorController.kt`](app/src/main/java/apex/browser/cursor/CursorController.kt) | `CursorController` | Framework-free controller owning the on-screen cursor: position/velocity, Choreographer move loop, synthetic hover/click/wheel/long-press dispatch. *(hot path for D-pad/gamepad input; ~1167 lines, kept browser-agnostic for lib extraction)* |
| [`CursorSettings.kt`](app/src/main/java/apex/browser/cursor/CursorSettings.kt) | `CursorSettings` | Small interface the host app implements to supply the cursor hotkey/speed/acceleration/fade/action-hold settings. |
| [`CursorView.kt`](app/src/main/java/apex/browser/cursor/CursorView.kt) | `CursorView` | Custom transparent View overlay that draws the arrow cursor (dark outline under white fill) at the position pushed by CursorController. |

#### `apex.browser.interpolator`

| File | Symbols | Purpose |
|---|---|---|
| [`BezierDecelerateInterpolator.kt`](app/src/main/java/apex/browser/interpolator/BezierDecelerateInterpolator.kt) | `BezierDecelerateInterpolator` | Interpolator wrapping a PathInterpolatorCompat cubic bezier for smooth decelerating animations. |

#### `apex.browser.keyboard`

| File | Symbols | Purpose |
|---|---|---|
| [`Shortcuts.kt`](app/src/main/java/apex/browser/keyboard/Shortcuts.kt) | `Shortcuts` | Builds the KeyboardShortcutInfo list of Ctrl/function-key bindings published to the system keyboard-shortcut helper panel. *(Reference-only: the file's TODO says BrowserActivity does not yet trigger actions from this list)* |

#### `apex.browser.list`

| File | Symbols | Purpose |
|---|---|---|
| [`RecyclerViewDialogItemAdapter.kt`](app/src/main/java/apex/browser/list/RecyclerViewDialogItemAdapter.kt) | `RecyclerViewDialogItemAdapter`, `DialogItemViewHolder` | RecyclerView.Adapter rendering DialogItem rows with a tinted icon and title and a click callback; DialogItemViewHolder holds the row views. |
| [`RecyclerViewStringAdapter.kt`](app/src/main/java/apex/browser/list/RecyclerViewStringAdapter.kt) | `RecyclerViewStringAdapter`, `SimpleStringViewHolder` | Generic RecyclerView.Adapter rendering title/secondary-text rows from lambdas, hiding empty secondary text and enabling marquee. |

#### `apex.browser.view`

| File | Symbols | Purpose |
|---|---|---|
| [`AddressBarLayout.kt`](app/src/main/java/apex/browser/view/AddressBarLayout.kt) | `AddressBarLayout` | Address-bar ConstraintLayout toggling its focusability on touch-mode changes so the field gets D-pad focus but stray focus does not open the popup. |
| [`BackgroundDrawable.kt`](app/src/main/java/apex/browser/view/BackgroundDrawable.kt) | `BackgroundDrawable` | TransitionDrawable subclass building a two-layer surface-to-primary color transition and guarding start/reverseTransition behind an isSelected flag. |
| [`CodeView.kt`](app/src/main/java/apex/browser/view/CodeView.kt) | `CodeView` | MultiAutoCompleteTextView code editor with auto-indent, tab-width spans, regex syntax highlighting, error-line marking and keyword autocomplete. *(Carries its own KeywordTokenizer and delayed highlight runnable; not the address-bar field)* |
| [`DynamicHeightViewPager.kt`](app/src/main/java/apex/browser/view/DynamicHeightViewPager.kt) | `DynamicHeightViewPager` | ViewPager that measures every child and shrinks its own height to the tallest page content, keeping the original spec when it is smaller. |
| [`ImageView.kt`](app/src/main/java/apex/browser/view/ImageView.kt) | `ImageView` | AppCompatImageView whose onDraw swallows exceptions to work around 'trying to use a recycled bitmap' crashes (issue #376). |
| [`LinearLayout.kt`](app/src/main/java/apex/browser/view/LinearLayout.kt) | `LinearLayout` | LinearLayout with a pluggable OnTouchListener consulted from onInterceptTouchEvent, used to catch toolbar swipes without breaking child views. |
| [`ProgressBar.kt`](app/src/main/java/apex/browser/view/ProgressBar.kt) | `ProgressBar` | Custom View drawing an animated page-load progress bar whose width transitions and fades in/out with a Bezier interpolator. |
| [`PullRefreshLayout.kt`](app/src/main/java/apex/browser/view/PullRefreshLayout.kt) | `PullRefreshLayout` | SwipeRefreshLayout subclass that reflectively forces ensureTarget and skips interception with no target, on horizontal scroll or on nested scrollables. *(Works around issues #60 and #285; improves odds but does not fully fix the pull-to-refresh bug)* |
| [`RenderingMode.kt`](app/src/main/java/apex/browser/view/RenderingMode.kt) | `RenderingMode` | IntEnum of the browser's rendering modes (normal, inverted, grayscale, inverted-grayscale, increased contrast) for inversion/contrast prefs. |
| [`SearchView.kt`](app/src/main/java/apex/browser/view/SearchView.kt) | `SearchView`, `PreFocusListener`, `EditListener` | AutoCompleteTextView for the address bar implementing the two-stage focus/edit model, IME guard for the leanback TV keyboard and popup suppression. *(Core of the URL-field focus/edit behaviour covered by scripts/tests/url_field_tests.py)* |
| [`TabInitializer.kt`](app/src/main/java/apex/browser/view/TabInitializer.kt) | `TabInitializer`, `UrlInitializer`, `HtmlPageFactoryInitializer`, `BundleInitializer` | TabInitializer interface plus Hilt-injected implementations seeding a new WebPageTab (URL, home, bookmarks, history, downloads, bundle, permission). *(14 small classes in one file; BundleInitializer falls back to loadUrl when restoreState fails)* |
| [`WebPageChromeClient.kt`](app/src/main/java/apex/browser/view/WebPageChromeClient.kt) | `WebPageChromeClient` | Per-WebView WebChromeClient handling progress, title/favicon, JS dialogs, geolocation and WebRTC prompts, window creation and fullscreen. *(Also implements WebRtcPermissionsView; resolves dependencies through a Hilt EntryPoint, not constructor injection)* |
| [`WebPageClient.kt`](app/src/main/java/apex/browser/view/WebPageClient.kt) | `WebPageClient`, `shouldInterceptRequest`, `shouldOverrideUrlLoading`, `onPageFinished` | WebViewClient: page lifecycle callbacks, ad-blocking request interception, SSL/error handling, URL-override app launch, userscript install. *(1350-line hot path for all page loads; Hilt dependencies come in via EntryPointAccessors, not constructor injection)* |
| [`WebPageHeader.kt`](app/src/main/java/apex/browser/view/WebPageHeader.kt) | `WebPageHeader`, `setFavicon`, `getFavicon`, `defaultFavicon` | Container holding one tab's favicon Bitmap and title, fed by the WebPageTab and read by the tab adapters; falls back to a shared default favicon. *(defaultFavicon is a static companion field shared by every tab instance)* |
| [`WebPageTab.kt`](app/src/main/java/apex/browser/view/WebPageTab.kt) | `WebPageTab` | Per-tab object owning a WebViewEx: creation and settings, dark/desktop mode, find-in-page, navigation and long-press handling. *(Hot path: the single tab controller all WebView interaction goes through; inner TouchListener/gesture and handler classes)* |
| [`WebViewEx.kt`](app/src/main/java/apex/browser/view/WebViewEx.kt) | `WebViewEx` | WebView subclass adding JS bridges for nested-scroll detection and blob downloads plus printing and custom key/touch dispatch. *(Holds BlobDownloadBridge/onConfirmDownload dialog flow and auto-destruction; comment says it exists to specialise WebView)* |

#### `apex.browser.view.webrtc`

| File | Symbols | Purpose |
|---|---|---|
| [`WebRtcPermissionsModel.kt`](app/src/main/java/apex/browser/view/webrtc/WebRtcPermissionsModel.kt) | `WebRtcPermissionsModel` | Singleton Hilt-injected model that grants or denies a page's WebRTC PermissionRequest, caching granted resources per origin host. |
| [`WebRtcPermissionsView.kt`](app/src/main/java/apex/browser/view/webrtc/WebRtcPermissionsView.kt) | `WebRtcPermissionsView` | Interface for a view that asks the user for runtime permissions and device resources, reporting the answer via callbacks. |

### Data & persistence

*Databases, repositories and the bookmark/download/history models.*

#### `apex.browser.bookmark`

| File | Symbols | Purpose |
|---|---|---|
| [`BookmarkImporter.kt`](app/src/main/java/apex/browser/bookmark/BookmarkImporter.kt) | `BookmarkImporter` | Interface for synchronously converting an InputStream into a list of Bookmark.Entry; supported formats are implementation details. |
| [`LegacyBookmarkImporter.kt`](app/src/main/java/apex/browser/bookmark/LegacyBookmarkImporter.kt) | `LegacyBookmarkImporter` | BookmarkImporter that delegates to BookmarkExporter.importBookmarksFromFileStream for files written by the old exporter. *(Legacy format path; NetscapeBookmarkFormatImporter handles the HTML format)* |
| [`NetscapeBookmarkFormatExporter.kt`](app/src/main/java/apex/browser/bookmark/NetscapeBookmarkFormatExporter.kt) | `NetscapeBookmarkFormatExporter` | Exporter writing bookmarks as a Netscape Bookmark File (HTML), grouped into a nested folder hierarchy with HTML escaping. |
| [`NetscapeBookmarkFormatImporter.kt`](app/src/main/java/apex/browser/bookmark/NetscapeBookmarkFormatImporter.kt) | `NetscapeBookmarkFormatImporter` | BookmarkImporter parsing Netscape bookmark HTML with Jsoup into folder-pathed Bookmark.Entry objects. *(Depends on Jsoup for the HTML parse)* |

#### `apex.browser.database`

| File | Symbols | Purpose |
|---|---|---|
| [`DatabaseDelegate.kt`](app/src/main/java/apex/browser/database/DatabaseDelegate.kt) | `DatabaseDelegate`, `databaseDelegate` | Kotlin read-only property delegate that caches a SQLiteDatabase and reopens it whenever the cached one has been closed. |
| [`WebPage.kt`](app/src/main/java/apex/browser/database/WebPage.kt) | `WebPage`, `Bookmark`, `SearchSuggestion`, `asFolder` | Data model for loadable pages: HistoryEntry, the sealed Bookmark tree (Entry/Folder/Root), SearchSuggestion, and the asFolder extension. |

#### `apex.browser.database.adblock`

| File | Symbols | Purpose |
|---|---|---|
| [`Host.kt`](app/src/main/java/apex/browser/database/adblock/Host.kt) | `Host` | Inline value class wrapping a single ad-block host name. |
| [`UserRulesDatabase.kt`](app/src/main/java/apex/browser/database/adblock/UserRulesDatabase.kt) | `UserRulesDatabase` | Singleton SQLiteOpenHelper implementing UserRulesRepository, storing user ad-block rules as UnifiedFilterResponse rows in the rules table. *(Uses databaseDelegate(); DomainMap persistence is deliberately limited to a single-domain map)* |
| [`UserRulesRepository.kt`](app/src/main/java/apex/browser/database/adblock/UserRulesRepository.kt) | `UserRulesRepository` | Repository interface for adding, removing and reading user ad-block rules, plus the block/noop/exclusion response constants. |

#### `apex.browser.database.bookmark`

| File | Symbols | Purpose |
|---|---|---|
| [`BookmarkDatabase.kt`](app/src/main/java/apex/browser/database/bookmark/BookmarkDatabase.kt) | `BookmarkDatabase` | Singleton SQLiteOpenHelper implementing BookmarkRepository: bookmark CRUD, folder rename/delete and sorted folder queries. *(onOpen rewrites legacy 'Fulguris' titles/folders to 'Apex')* |
| [`BookmarkExporter.java`](app/src/main/java/apex/browser/database/bookmark/BookmarkExporter.java) | `BookmarkExporter` | Static Java helper importing default bookmarks from raw assets and importing/exporting bookmark lists as line-delimited JSON streams. |
| [`BookmarkRepository.kt`](app/src/main/java/apex/browser/database/bookmark/BookmarkRepository.kt) | `BookmarkRepository` | RxJava interface contract for the bookmark database: find/add/edit/delete bookmarks, folder operations, sorted queries and count. |

#### `apex.browser.database.downloads`

| File | Symbols | Purpose |
|---|---|---|
| [`DownloadEntry.kt`](app/src/main/java/apex/browser/database/downloads/DownloadEntry.kt) | `DownloadEntry` | Data class for one downloads-database row: source URL, file-name title and human-readable content size. |
| [`DownloadsDatabase.kt`](app/src/main/java/apex/browser/database/downloads/DownloadsDatabase.kt) | `DownloadsDatabase` | Singleton SQLiteOpenHelper implementing DownloadsRepository over the download table with RxJava Single/Maybe/Completable queries. |
| [`DownloadsRepository.kt`](app/src/main/java/apex/browser/database/downloads/DownloadsRepository.kt) | `DownloadsRepository` | RxJava interface contract for the downloads database: isDownload, find by URL, add, delete, list and count. |

#### `apex.browser.database.history`

| File | Symbols | Purpose |
|---|---|---|
| [`HistoryDatabase.kt`](app/src/main/java/apex/browser/database/history/HistoryDatabase.kt) | `HistoryDatabase` | Singleton @WorkerThread SQLiteOpenHelper implementing HistoryRepository: visit, delete, search and last-100 history queries. *(visitHistoryEntry purges legacy malformed rows and de-duplicates by AddressInput.historyKey)* |
| [`HistoryRepository.kt`](app/src/main/java/apex/browser/database/history/HistoryRepository.kt) | `HistoryRepository` | RxJava interface contract for the history database: delete all/one, record a visit, search titles and URLs, list last 100 visits. |

#### `apex.browser.download`

| File | Symbols | Purpose |
|---|---|---|
| [`DownloadHandler.java`](app/src/main/java/apex/browser/download/DownloadHandler.java) | `DownloadHandler`, `onDownloadStart`, `onDownloadStartWithFilename`, `onDownloadStartNoStream` | Hilt @Singleton service handling WebView download requests: streaming-app resolution, storage checks and enqueueing into DownloadManager. *(First tries an ACTION_VIEW handler for A/V content before falling back to the system download manager)* |
| [`FetchUrlMimeType.java`](app/src/main/java/apex/browser/download/FetchUrlMimeType.java) | `FetchUrlMimeType`, `Result` | RxJava Single helper that fetches HTTP headers to correct the mime type and enqueues the DownloadManager request, returning filename and download id. *(Legacy A.C.R. code used only when the mime type is unknown (long-press download))* |
| [`LightningDownloadListener.kt`](app/src/main/java/apex/browser/download/LightningDownloadListener.kt) | `LightningDownloadListener`, `onDownloadStart`, `onReceive`, `downloadBlobUrl` | WebView DownloadListener and BroadcastReceiver that starts downloads, handles blob: URLs and posts completion or failure notifications. *(Pulls its dependencies through a HiltEntryPoint because injection in the broadcast receiver did not work; async completion arrives via ACTION_DOWNLOAD_COMPLETE)* |
| [`WebAddress.java`](app/src/main/java/apex/browser/download/WebAddress.java) | `WebAddress` | Package-private regex parser normalising user-typed addresses into scheme, authority, host, port and path for the download handler. *(Legacy A.C.R. parser, no public visibility outside apex.browser.download)* |

#### `apex.browser.rx`

| File | Symbols | Purpose |
|---|---|---|
| [`BroadcastReceiverDisposable.kt`](app/src/main/java/apex/browser/rx/BroadcastReceiverDisposable.kt) | `BroadcastReceiverDisposable` | RxJava Disposable that unregisters a BroadcastReceiver from its Context exactly once, guarding with an AtomicBoolean. |
| [`BroadcastReceiverObservable.kt`](app/src/main/java/apex/browser/rx/BroadcastReceiverObservable.kt) | `BroadcastReceiverObservable` | RxJava Observable that registers a BroadcastReceiver on the Application for one action and emits each matching Intent to subscribers. |

### Settings & preferences

*The settings UI tree and the preference back-ends that persist it.*

#### `apex.browser.settings`

| File | Symbols | Purpose |
|---|---|---|
| [`Config.kt`](app/src/main/java/apex/browser/settings/Config.kt) | `Config` | Model for one custom configuration: maps a config id to its shared-preferences file, builds a localized display name and can delete that file. *(each device configuration (orientation/rotation/smallest-width-dp) owns its own shared_prefs XML file)* |
| [`NewTabPosition.kt`](app/src/main/java/apex/browser/settings/NewTabPosition.kt) | `NewTabPosition` | IntEnum preference value defining where a new tab is inserted: before/after the current tab or at the start/end of the tab list. |
| [`NoYesAsk.kt`](app/src/main/java/apex/browser/settings/NoYesAsk.kt) | `NoYesAsk` | IntEnum tri-state preference value (NO/YES/ASK) used e.g. to decide what to do with a third-party associated with a web site. *(class name is referenced as a string from resource XML)* |

#### `apex.browser.settings.fragment`

| File | Symbols | Purpose |
|---|---|---|
| [`AboutSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/AboutSettingsFragment.kt) | `AboutSettingsFragment` | Settings Fragment showing app/WebView/Android version info and checking for updates over Volley. *(update check runs in onResume only; Volley queue is tagged and cancelled in onStop)* |
| [`AbstractSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/AbstractSettingsFragment.kt) | `AbstractSettingsFragment`, `PREFERENCE_KEY` | Base settings Fragment wiring PreferenceFragmentBase: XML resource injection, back-button hiding, flash-on-request and preference builder helpers. *(base class every settings screen in this unit extends)* |
| [`AdBlockSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/AdBlockSettingsFragment.kt) | `AdBlockSettingsFragment` | Hilt settings Fragment driving ad-block toggles, ABP filter-list download/update modes and per-list block-list management. *(injects AbpListUpdater/AbpBlockerManager; defers block-list reload until onDestroy)* |
| [`AdvancedSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/AdvancedSettingsFragment.kt) | `AdvancedSettingsFragment` | Hilt settings Fragment backed by preference_advanced.xml exposing the app's advanced options. |
| [`BackupSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/BackupSettingsFragment.kt) | `BackupSettingsFragment` | Hilt settings Fragment for bookmark import/export, session export/import, whole-settings backup/restore and settings reset. *(concentrates several unrelated backup flows (bookmarks, sessions, settings) plus reset)* |
| [`BottomSheetDialogFragment.kt`](app/src/main/java/apex/browser/settings/fragment/BottomSheetDialogFragment.kt) | `BottomSheetDialogFragment`, `Observer` | BottomSheetDialogFragment hosting nested settings fragments, with back-stack back handling and cancel observers. *(keeps a no-arg constructor so it survives activity recreation)* |
| [`ConfigurationCustomSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/ConfigurationCustomSettingsFragment.kt) | `ConfigurationCustomSettingsFragment` | Configuration settings Fragment for a user-defined custom configuration: uses that config's prefs file, shows its name and deletes it. *(blocks on a nested Looper.loop() while the deletion dialog is up)* |
| [`ConfigurationSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/ConfigurationSettingsFragment.kt) | `ConfigurationSettingsFragment`, `setDefaultIfNeeded` | Abstract settings Fragment base for per-configuration screens that applies runtime-computed defaults to preference widgets. |
| [`ConsoleFragment.kt`](app/src/main/java/apex/browser/settings/fragment/ConsoleFragment.kt) | `ConsoleFragment` | Settings Fragment listing the current tab's captured JavaScript console messages as preferences, icon-coded by message level. |
| [`CookiesSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/CookiesSettingsFragment.kt) | `CookiesSettingsFragment` | Settings Fragment listing CookieManager cookies per domain with copy-to-clipboard and delete-all-page-cookies actions. *(Deletes cookies across the current tab URL's host, parent domains and path segments)* |
| [`DebugSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/DebugSettingsFragment.kt) | `DebugSettingsFragment` | Hilt settings Fragment for the developer page: LeakCanary and crash-log switches plus tap targets that open the crash log folder. |
| [`DetailSwitchPreference.kt`](app/src/main/java/apex/browser/settings/fragment/DetailSwitchPreference.kt) | `DetailSwitchPreference` | Custom SwitchPreference separating the switch toggle from the row click so the row navigates to details while the switch flips the value. *(Uses widgetLayoutResource R.layout.detail_switch_preference_widget with id detail_switch_widget)* |
| [`DisplaySettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/DisplaySettingsFragment.kt) | `DisplaySettingsFragment` | Settings Fragment for appearance: theme, accent, browser text size, rendering mode, locale and per-configuration entries. |
| [`DomainSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/DomainSettingsFragment.kt) | `DomainSettingsFragment` | Per-domain settings Fragment using default or sub-domain prefs XML, with geolocation switch, parent breadcrumb and reset/delete actions. |
| [`DomainsSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/DomainsSettingsFragment.kt) | `DomainsSettingsFragment` | Settings Fragment listing visited domains with favicons via RxJava to open or bulk-delete their per-domain settings. *(Staggers domain preference creation with an initial 300 ms delay plus 1 ms increments)* |
| [`DownloadsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/DownloadsFragment.kt) | `DownloadsFragment` | Hilt PreferenceFragmentCompat listing DownloadManager downloads with progress and per-item actions: open, share, redownload, remove, delete file, clean or clear all. *(Large (~1873 lines) downloads manager screen; watches the DownloadManager DB via a ContentObserver plus a BroadcastReceiver and rebuilds preferences incrementally)* |
| [`ExtensionSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/ExtensionSettingsFragment.kt) | `ExtensionSettingsFragment` | Hilt settings PreferenceFragment for a single userscript: shows name, description, version, author, namespace and match URLs, plus view-source and delete actions. *(Per-script state lives in its own SharedPreferences file named userscript_<scriptId>; newInstance takes a script_id argument and finishes the activity if it is missing)* |
| [`ExtensionsSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/ExtensionsSettingsFragment.kt) | `ExtensionsSettingsFragment` | Hilt settings PreferenceFragment listing installed userscripts with per-script enable switches, a global extensions switch, and icon loading. *(Rebuilds the script list in onResume so scripts installed from the web appear immediately)* |
| [`Fragment.kt`](app/src/main/java/apex/browser/settings/fragment/Fragment.kt) | `Fragment` | Minimal open PreferenceFragmentCompat base taking a preferences XML resource id and calling setPreferencesFromResource in onCreatePreferences. *(Appears unused/legacy: no class in the module extends it, settings fragments go through PreferenceFragmentBase / AbstractSettingsFragment instead)* |
| [`GeneralSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/GeneralSettingsFragment.kt) | `GeneralSettingsFragment` | PreferenceFragmentCompat screen wiring the general settings: search engine, homepage, user agent, downloads, text encoding and network engine. *(largest settings screen (747 lines); Hilt-injected SearchEngineProvider, UserPreferences and NetworkEngineManager)* |
| [`LandscapeSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/LandscapeSettingsFragment.kt) | `LandscapeSettingsFragment` | Configuration settings fragment that loads the landscape-specific shared preference file via LandscapePreferences. *(sets preferenceManager.sharedPreferencesName in onCreatePreferences, the earliest legal point)* |
| [`MaterialListPreferenceDialogFragment.kt`](app/src/main/java/apex/browser/settings/fragment/MaterialListPreferenceDialogFragment.kt) | `MaterialListPreferenceDialogFragment`, `showListPreferenceDialog` | Material-themed ListPreference dialog fragment plus the showListPreferenceDialog extension on PreferenceFragmentCompat. *(taken from a Stack Overflow answer; re-implements button-result tracking because mWhichButtonClicked cannot be set)* |
| [`MenusSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/MenusSettingsFragment.kt) | `MenusSettingsFragment` | Settings screen configuring the main and tab menus, letting items be reordered or swiped by drag and drop via ItemTouchHelper. *(588 lines; reorders preferences through a RecyclerView SimpleCallback on the preference list)* |
| [`OptionsSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/OptionsSettingsFragment.kt) | `OptionsSettingsFragment` | Options bottom-sheet settings screen exposing configuration, domain and full-menu entries for the current browser activity. *(hides domain settings in incognito when the domain has no existing DomainPreferences)* |
| [`PageHistorySettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/PageHistorySettingsFragment.kt) | `PageHistorySettingsFragment` | Fragment listing the current tab's WebView back/forward history as clickable preferences that jump to a history entry. *(fetches missing favicons through FaviconModel with RxJava network/main schedulers)* |
| [`PortraitSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/PortraitSettingsFragment.kt) | `PortraitSettingsFragment` | Configuration settings fragment that loads the portrait-specific shared preference file via PortraitPreferences. *(twin of LandscapeSettingsFragment, differences are only the preference file and titles)* |
| [`PrivacySettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/PrivacySettingsFragment.kt) | `PrivacySettingsFragment` | Privacy settings screen with clear cache/history/cookies/web-storage actions and privacy switches such as DNT and WebRTC. *(hides analytics and crash-report preferences when the Firebase classes are absent)* |
| [`RedirectSponsorshipSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/RedirectSponsorshipSettingsFragment.kt) | `RedirectSponsorshipSettingsFragment` | Abstract sponsorship settings fragment for non-Play variants that reveals the Play Store entry and shares the app URL. *(abstract; concrete SponsorshipSettingsFragment subclasses live in the fdroid, download and agent flavor source sets)* |
| [`RequestFragment.kt`](app/src/main/java/apex/browser/settings/fragment/RequestFragment.kt) | `RequestFragment` | Detail fragment rendering one page request's URL, blocked status, URL parts, query parameters and timestamp as preferences. *(reads url/was_blocked/timestamp from fragment arguments passed by RequestsFragment)* |
| [`RequestsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/RequestsFragment.kt) | `RequestsFragment` | Fragment listing the current tab's page requests grouped by domain, each row opening RequestFragment with its details. *(reads records from WebPageClient.getPageRequests() of the current tab)* |
| [`ResponsiveSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/ResponsiveSettingsFragment.kt) | `ResponsiveSettingsFragment` | PreferenceHeaderFragmentCompat host giving single-pane settings on narrow screens and two-pane on wide ones, with breadcrumb titles. *(main entry point of the settings UI; title stack is read by SettingsActivity)* |
| [`RootSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/RootSettingsFragment.kt) | `RootSettingsFragment` | PreferenceFragmentBase rendering the root settings header list from R.xml.preferences_root. *(used as the left/header pane; release-only debug-page hiding is commented out)* |
| [`ScrollbarsSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/ScrollbarsSettingsFragment.kt) | `ScrollbarsSettingsFragment` | Hilt settings fragment (AbstractSettingsFragment) hosting the scrollbars screen R.xml.preference_scrollbars. |
| [`SummaryUpdater.kt`](app/src/main/java/apex/browser/settings/fragment/SummaryUpdater.kt) | `SummaryUpdater` | Tiny helper wrapping a Preference and writing its summary text from settings click handlers. |
| [`TabSettingsFragment.kt`](app/src/main/java/apex/browser/settings/fragment/TabSettingsFragment.kt) | `TabSettingsFragment` | Hilt settings fragment (AbstractSettingsFragment) hosting the tab settings screen R.xml.preference_tab. |

#### `apex.browser.settings.preferences`

| File | Symbols | Purpose |
|---|---|---|
| [`ConfigurationCustomPreferences.kt`](app/src/main/java/apex/browser/settings/preferences/ConfigurationCustomPreferences.kt) | `ConfigurationCustomPreferences` | ConfigurationPreferences variant for user-created configurations, supplying defaults from a static iDefaults map. *(@Singleton is commented out; instances are built manually with a SharedPreferences and ScreenSize)* |
| [`ConfigurationDefaults.kt`](app/src/main/java/apex/browser/settings/preferences/ConfigurationDefaults.kt) | `ConfigurationDefaults` | Interface exposing per-key default boolean/integer/float lookups and a defaults map for configuration preferences. |
| [`ConfigurationPreferences.kt`](app/src/main/java/apex/browser/settings/preferences/ConfigurationPreferences.kt) | `ConfigurationPreferences` | Abstract base exposing orientation-specific browser prefs (toolbars, tabs, desktop width, cutout) via SharedPreferences delegates. |
| [`DeveloperPreferences.kt`](app/src/main/java/apex/browser/settings/preferences/DeveloperPreferences.kt) | `DeveloperPreferences` | Hilt @Singleton wrapping @DevPrefs SharedPreferences for debug flags (LeakCanary, initial Tor/I2P checks). |
| [`DomainPreferences.kt`](app/src/main/java/apex/browser/settings/preferences/DomainPreferences.kt) | `DomainPreferences` | Per-domain SharedPreferences with override/parent fallback up to the top private domain, plus geolocation permission and file management. *(504 lines; each instance recursively builds a parent DomainPreferences, and companion object deletes/normalises the [Domain] pref files)* |
| [`IntEnum.kt`](app/src/main/java/apex/browser/settings/preferences/IntEnum.kt) | `IntEnum` | Interface marking an enum value that also exposes an integer representation via value. |
| [`LandscapePreferences.kt`](app/src/main/java/apex/browser/settings/preferences/LandscapePreferences.kt) | `LandscapePreferences` | Hilt @Singleton ConfigurationPreferences bound to @PrefsLandscape, with landscape defaults in a static iDefaults map. |
| [`LocaleListPreference.java`](app/src/main/java/apex/browser/settings/preferences/LocaleListPreference.java) | `LocaleListPreference` | Java ListPreference for picking the app language, building locale entries and skipping scripts the device cannot render. *(taken from Mozilla Focus/GeckoLocaleList; uses AsyncTask for locale list loading)* |
| [`PortraitPreferences.kt`](app/src/main/java/apex/browser/settings/preferences/PortraitPreferences.kt) | `PortraitPreferences` | Hilt @Singleton ConfigurationPreferences bound to @PrefsPortrait, with portrait defaults in a static iDefaults map. *(getDefaultFloat reads LandscapePreferences.iDefaults (likely copy/paste))* |
| [`UserPreferences.kt`](app/src/main/java/apex/browser/settings/preferences/UserPreferences.kt) | `UserPreferences` | Hilt @Singleton aggregating app-wide user settings as SharedPreferences-backed property delegates. *(main access point for user settings; kdoc warns XML defaults may differ from the defaults declared here)* |
| [`UserPreferencesExtensions.kt`](app/src/main/java/apex/browser/settings/preferences/UserPreferencesExtensions.kt) | `userAgent`, `webViewEngineVersion`, `USER_AGENTS_ORDERED`, `setReducedClientHints` | Top-level extension functions building the user-agent string per choice and reducing WebView Client Hints metadata. |

#### `apex.browser.settings.preferences.delegates`

| File | Symbols | Purpose |
|---|---|---|
| [`BooleanPreference.kt`](app/src/main/java/apex/browser/settings/preferences/delegates/BooleanPreference.kt) | `BooleanPreferenceDelegate`, `booleanPreference` | SharedPreferences-backed Boolean property delegate with booleanPreference factory overloads for string and resource defaults. *(uses the global app instance to resolve string resources; the delegate class itself is private)* |
| [`EnumPreference.kt`](app/src/main/java/apex/browser/settings/preferences/delegates/EnumPreference.kt) | `EnumPreference`, `enumPreference` | SharedPreferences-backed enum property delegate persisting enum names as strings, with reified enumPreference factories. |
| [`FloatPreference.kt`](app/src/main/java/apex/browser/settings/preferences/delegates/FloatPreference.kt) | `floatPreference`, `safeFloatPreference`, `floatResPreference`, `FloatPreferenceDelegate` | SharedPreferences-backed property delegate factories exposing Float settings as ReadWriteProperty, incl. a ClassCastException-tolerant variant. *(safeFloatPreference self-heals settings migrated from an int-backed SeekBarPreference)* |
| [`IntPreference.kt`](app/src/main/java/apex/browser/settings/preferences/delegates/IntPreference.kt) | `intPreference`, `intResPreference`, `IntPreferenceDelegate` | SharedPreferences-backed property delegate factories exposing Int settings as ReadWriteProperty, keyed by name or string resource. *(intResPreference defaults from an integer resource)* |
| [`NullableStringPreference.kt`](app/src/main/java/apex/browser/settings/preferences/delegates/NullableStringPreference.kt) | `nullableStringPreference`, `NullableStringPreferenceDelegate` | SharedPreferences-backed property delegate factory exposing nullable String settings as ReadWriteProperty. |
| [`StringPreference.kt`](app/src/main/java/apex/browser/settings/preferences/delegates/StringPreference.kt) | `stringPreference`, `StringPreferenceDelegate` | SharedPreferences-backed property delegate factories exposing non-null String settings, keyed by name or string resource. *(getValue swallows exceptions (int-to-string enum migration) and falls back to the default)* |

### Search & suggestions

*Search engines, the search overlay and suggestion providers.*

#### `apex.browser.search`

| File | Symbols | Purpose |
|---|---|---|
| [`AddressInput.kt`](app/src/main/java/apex/browser/search/AddressInput.kt) | `AddressInput` | Pure address-bar helpers: URL-vs-search classification, percent-decoding for display, search-page query extraction and history de-dup keys. *(Shared source of truth for what the address bar shows; used by the toolbar field and the search overlay)* |
| [`RecentSearches.kt`](app/src/main/java/apex/browser/search/RecentSearches.kt) | `RecentSearches` | Stores the user's recent search queries (max 10, newest first) as a JSON array in default SharedPreferences, with add/clear/restore. *(Stores queries only, never result URLs; incognito sessions must not touch it)* |
| [`SearchEngineProvider.kt`](app/src/main/java/apex/browser/search/SearchEngineProvider.kt) | `SearchEngineProvider` | Hilt @Reusable provider that maps the user's preference to a search engine, its suggestions repository, a preference index and the full engine list. *(Index constants here must stay in sync with the search-engine preference entries)* |
| [`SearchOverlayAdapter.kt`](app/src/main/java/apex/browser/search/SearchOverlayAdapter.kt) | `SearchOverlayAdapter` | RecyclerView adapter for the search overlay's flat row list: DiffUtil updates, lazy favicon fetching and match highlighting. *(Per-URL favicon subscription map guards against a late icon landing on a recycled row)* |
| [`SearchOverlayController.kt`](app/src/main/java/apex/browser/search/SearchOverlayController.kt) | `SearchOverlayController` | Controller that inflates and drives the full-screen search overlay: local suggestions, engine chips, favicons and navigate/fill/dismiss callbacks. *(Largest file in the unit (~1000 lines); obtains repositories through a HiltEntryPoint, not constructor injection)* |
| [`SearchOverlayRows.kt`](app/src/main/java/apex/browser/search/SearchOverlayRows.kt) | `SearchOverlayRow` | Sealed class modelling one overlay result line as either a glyph Action row (go/search/recent) or a Site bookmark/history row. *(Provides the stable id and highlightQuery used by the overlay adapter)* |
| [`SuggestionViewHolder.kt`](app/src/main/java/apex/browser/search/SuggestionViewHolder.kt) | `SuggestionViewHolder` | Plain view-holder caching the icon, title, url and insert-button views of a two_line_autocomplete suggestion row. |
| [`Suggestions.kt`](app/src/main/java/apex/browser/search/Suggestions.kt) | `Suggestions` | Enum of the selectable search-suggestion providers (none, Google, DuckDuckGo, Baidu, Naver) with index mapping. |
| [`SuggestionsAdapter.kt`](app/src/main/java/apex/browser/search/SuggestionsAdapter.kt) | `SuggestionsAdapter` | BaseAdapter/Filterable that fills the autocomplete dropdown from bookmarks, history and the engine's network suggestions. *(Uses a HiltEntryPoint and a SearchFilter RxJava pipeline; incognito swaps in NoOpSuggestionsRepository)* |

#### `apex.browser.search.engine`

| File | Symbols | Purpose |
|---|---|---|
| [`AskSearch.kt`](app/src/main/java/apex/browser/search/engine/AskSearch.kt) | `AskSearch` | BaseSearchEngine subclass holding the Ask icon asset, query URL prefix and title string resource. |
| [`BaiduSearch.kt`](app/src/main/java/apex/browser/search/engine/BaiduSearch.kt) | `BaiduSearch` | BaseSearchEngine subclass holding the Baidu icon asset, query URL prefix and title string resource. |
| [`BaseSearchEngine.kt`](app/src/main/java/apex/browser/search/engine/BaseSearchEngine.kt) | `BaseSearchEngine` | Open base class for a search engine: icon URL, query URL prefix and title string resource, with component destructors. |
| [`BingSearch.kt`](app/src/main/java/apex/browser/search/engine/BingSearch.kt) | `BingSearch` | BaseSearchEngine subclass holding the Bing icon asset, query URL prefix and title string resource. |
| [`BraveSearch.kt`](app/src/main/java/apex/browser/search/engine/BraveSearch.kt) | `BraveSearch` | BaseSearchEngine subclass holding the Brave icon asset, query URL prefix and title string resource. |
| [`CustomSearch.kt`](app/src/main/java/apex/browser/search/engine/CustomSearch.kt) | `CustomSearch` | BaseSearchEngine subclass built from the user's own query URL preference and configured engine icon. *(The only engine taking runtime preferences)* |
| [`DuckLiteNoJSSearch.kt`](app/src/main/java/apex/browser/search/engine/DuckLiteNoJSSearch.kt) | `DuckLiteNoJSSearch` | BaseSearchEngine subclass holding the DuckDuckGo Lite no-JS icon asset, query URL prefix and title string resource. |
| [`DuckLiteSearch.kt`](app/src/main/java/apex/browser/search/engine/DuckLiteSearch.kt) | `DuckLiteSearch` | BaseSearchEngine subclass holding the DuckDuckGo Lite icon asset, query URL prefix and title string resource. |
| [`DuckNoJSSearch.kt`](app/src/main/java/apex/browser/search/engine/DuckNoJSSearch.kt) | `DuckNoJSSearch` | BaseSearchEngine subclass holding the DuckDuckGo html (no-JS) icon asset, query URL prefix and title string resource. |
| [`DuckSearch.kt`](app/src/main/java/apex/browser/search/engine/DuckSearch.kt) | `DuckSearch` | BaseSearchEngine subclass holding the DuckDuckGo icon asset, query URL prefix and title string resource. |
| [`EcosiaSearch.kt`](app/src/main/java/apex/browser/search/engine/EcosiaSearch.kt) | `EcosiaSearch` | BaseSearchEngine subclass holding the Ecosia icon asset, query URL prefix and title string resource. |
| [`EkoruSearch.kt`](app/src/main/java/apex/browser/search/engine/EkoruSearch.kt) | `EkoruSearch` | BaseSearchEngine subclass holding the Ekoru icon asset, query URL prefix and title string resource. |
| [`GoogleSearch.kt`](app/src/main/java/apex/browser/search/engine/GoogleSearch.kt) | `GoogleSearch` | BaseSearchEngine subclass holding the Google icon asset, query URL prefix and title string resource. *(Default fallback engine in SearchEngineProvider)* |
| [`MojeekSearch.kt`](app/src/main/java/apex/browser/search/engine/MojeekSearch.kt) | `MojeekSearch` | BaseSearchEngine subclass holding the Mojeek icon asset, query URL prefix and title string resource. |
| [`NaverSearch.kt`](app/src/main/java/apex/browser/search/engine/NaverSearch.kt) | `NaverSearch` | BaseSearchEngine subclass holding the Naver icon asset, query URL prefix and title string resource. |
| [`PerplexitySearch.kt`](app/src/main/java/apex/browser/search/engine/PerplexitySearch.kt) | `PerplexitySearch` | BaseSearchEngine subclass holding the Perplexity icon asset, query URL prefix and title string resource. *(Has no native autosuggest endpoint, so suggestions fall back to the user's chosen provider)* |
| [`QwantLiteSearch.kt`](app/src/main/java/apex/browser/search/engine/QwantLiteSearch.kt) | `QwantLiteSearch` | BaseSearchEngine subclass holding the Qwant Lite icon asset, query URL prefix and title string resource. |
| [`QwantSearch.kt`](app/src/main/java/apex/browser/search/engine/QwantSearch.kt) | `QwantSearch` | BaseSearchEngine subclass holding the Qwant icon asset, query URL prefix and title string resource. |
| [`SearxSearch.kt`](app/src/main/java/apex/browser/search/engine/SearxSearch.kt) | `SearxSearch` | BaseSearchEngine subclass holding the Searx icon asset, query URL prefix of a public instance and title string resource. *(Points at a hard-coded public searx instance (searx.prvcy.eu))* |
| [`StartPageMobileSearch.kt`](app/src/main/java/apex/browser/search/engine/StartPageMobileSearch.kt) | `StartPageMobileSearch` | BaseSearchEngine subclass holding the StartPage mobile icon asset, query URL prefix and title string resource. |
| [`StartPageSearch.kt`](app/src/main/java/apex/browser/search/engine/StartPageSearch.kt) | `StartPageSearch` | BaseSearchEngine subclass holding the StartPage icon asset, query URL prefix and title string resource. |
| [`YahooNoJSSearch.kt`](app/src/main/java/apex/browser/search/engine/YahooNoJSSearch.kt) | `YahooNoJSSearch` | BaseSearchEngine subclass holding the Yahoo mobile no-JS icon asset, query URL prefix and title string resource. |
| [`YahooSearch.kt`](app/src/main/java/apex/browser/search/engine/YahooSearch.kt) | `YahooSearch` | BaseSearchEngine subclass holding the Yahoo icon asset, query URL prefix and title string resource. |
| [`YandexSearch.kt`](app/src/main/java/apex/browser/search/engine/YandexSearch.kt) | `YandexSearch` | BaseSearchEngine subclass holding the Yandex icon asset, query URL prefix and title string resource. |

#### `apex.browser.search.suggestions`

| File | Symbols | Purpose |
|---|---|---|
| [`BaiduSuggestionsModel.kt`](app/src/main/java/apex/browser/search/suggestions/BaiduSuggestionsModel.kt) | `BaiduSuggestionsModel` | Baidu autosuggest provider building the suggestion.baidu.com OpenSearch URL (GBK-encoded) and parsing its JSON array into SearchSuggestion rows. |
| [`BaseSuggestionsModel.kt`](app/src/main/java/apex/browser/search/suggestions/BaseSuggestionsModel.kt) | `BaseSuggestionsModel` | Abstract RxJava suggestions repository: encodes the query, performs the autosuggest HTTP call and parses it into SearchSuggestions. *(Blocking OkHttp call runs inside Single.fromCallable, so callers must subscribe off the UI thread)* |
| [`BingSuggestionsModel.kt`](app/src/main/java/apex/browser/search/suggestions/BingSuggestionsModel.kt) | `BingSuggestionsModel` | Suggestions provider that queries api.bing.com/osjson.aspx and parses the OpenSearch JSON pair into SearchSuggestion phrases. *(Subclasses BaseSuggestionsModel (not in this unit); overrides createQueryUrl and parseResults only)* |
| [`BraveSuggestionsModel.kt`](app/src/main/java/apex/browser/search/suggestions/BraveSuggestionsModel.kt) | `BraveSuggestionsModel` | Suggestions provider that queries search.brave.com/api/suggest and parses the flat JSON pair into SearchSuggestion phrases. |
| [`DuckSuggestionsModel.kt`](app/src/main/java/apex/browser/search/suggestions/DuckSuggestionsModel.kt) | `DuckSuggestionsModel` | Suggestions provider that queries duckduckgo.com/ac/ and maps the JSON array's "phrase" fields to SearchSuggestions. |
| [`GoogleSuggestionsModel.kt`](app/src/main/java/apex/browser/search/suggestions/GoogleSuggestionsModel.kt) | `GoogleSuggestionsModel` | Suggestions provider that queries suggestqueries.google.com/complete/search (toolbar XML) and pulls suggestion tags via XmlPullParser. *(Companion holds one lazily created shared XmlPullParser instance reused across parses)* |
| [`NaverSuggestionsModel.kt`](app/src/main/java/apex/browser/search/suggestions/NaverSuggestionsModel.kt) | `NaverSuggestionsModel` | Suggestions provider that queries ac.search.naver.com/nx/ac with the Naver JSON parameters and maps items[0][n][0] to SearchSuggestions. |
| [`NoOpSuggestionsRepository.kt`](app/src/main/java/apex/browser/search/suggestions/NoOpSuggestionsRepository.kt) | `NoOpSuggestionsRepository` | SuggestionsRepository implementation that never fetches, always emitting an empty Single list. *(Used when search suggestions are disabled or unsupported)* |
| [`RequestFactory.kt`](app/src/main/java/apex/browser/search/suggestions/RequestFactory.kt) | `RequestFactory` | Interface abstracting creation of a GET suggestions Request for an HttpUrl with a given encoding. |
| [`SuggestionsRepository.kt`](app/src/main/java/apex/browser/search/suggestions/SuggestionsRepository.kt) | `SuggestionsRepository` | Repository interface whose resultsForSearch returns an RxJava Single of SearchSuggestion lists for a raw query. |

### Ad blocking

*The ad-blocker pipeline and the vendored YuzuBrowser filter engine.*

#### `apex.browser.adblock`

| File | Symbols | Purpose |
|---|---|---|
| [`AbpBlocker.kt`](app/src/main/java/apex/browser/adblock/AbpBlocker.kt) | `AbpBlocker` | Filter-matching engine that decides block, allow or modify for a ContentRequest using user rules and per-prefix FilterContainers. *(Hot path: runs for every page resource request; also holds the KNOWN_AD_DOMAINS fast-path list and Uri/header helper extensions)* |
| [`AbpBlockerManager.kt`](app/src/main/java/apex/browser/adblock/AbpBlockerManager.kt) | `AbpBlockerManager`, `WebkitCookieManager` | Singleton AdBlocker that loads/joins ABP filter lists and answers WebResourceRequest with a blocked or modified WebResourceResponse. *(Blocks its worker thread in shouldBlock until lists are loaded; private WebkitCookieManager bridges okhttp cookies to WebView CookieManager)* |
| [`AbpListUpdater.kt`](app/src/main/java/apex/browser/adblock/AbpListUpdater.kt) | `AbpListUpdater` | Downloads and parses http/file ad-block list entities into filter files and element filters, derived from yuzu's AbpUpdateService. *(Uses runBlocking with an OkHttp client whose timeouts are all 5 minutes; honours the AbpUpdateMode auto-update policy)* |
| [`AbpUpdateMode.kt`](app/src/main/java/apex/browser/adblock/AbpUpdateMode.kt) | `AbpUpdateMode` | IntEnum of the block-list auto-update policy (ALWAYS, NONE, WIFI_ONLY) stored as an Int user preference. *(KDoc wrongly describes it as 'the browser's available rendering modes' (copy-paste from a rendering-mode enum))* |
| [`AbpUserRules.kt`](app/src/main/java/apex/browser/adblock/AbpUserRules.kt) | `AbpUserRules`, `USER_BLOCKED` | Hilt singleton holding uBlock-style user allow/block rules, backed by UserRulesRepository and a UserFilterContainer. *(Adds/removes persist via GlobalScope.launch on Dispatchers.IO; loads the DB lazily on first use)* |
| [`AdBlocker.kt`](app/src/main/java/apex/browser/adblock/AdBlocker.kt) | `AdBlocker` | Ad blocking interface whose single method maps a WebResourceRequest plus page URL to a blocking WebResourceResponse or null. *(isAd/loadScript are commented out: element hiding is currently disabled)* |
| [`AdblockStats.kt`](app/src/main/java/apex/browser/adblock/AdblockStats.kt) | `AdblockStats` | Singleton holding the live ad-block counters behind the homepage Protection card: total ads blocked, the third-party subset counted as trackers, and an estimated bytes-saved figure, persisted across launches. *(Thread-safe (called from several WebView threads); throttles disk flushes to every 32 events or 60 s, and bytes-saved is a coarse per-content-type estimate rather than a real measurement)* |
| [`BlockerResponse.kt`](app/src/main/java/apex/browser/adblock/BlockerResponse.kt) | `BlockerResponse`, `BlockResponse`, `ModifyResponse`, `BlockResourceResponse` | Response model returned by the blocker - block, header/URL modification or resource substitution - plus the uBlock resource-name constants. *(BlockResourceResponse translates uBo filter alias names to the bundled resource filenames)* |
| [`NoOpAdBlocker.kt`](app/src/main/java/apex/browser/adblock/NoOpAdBlocker.kt) | `NoOpAdBlocker` | Reusable Hilt-injectable AdBlocker whose shouldBlock always returns null, used when ad blocking is off. *(KDoc still references the removed isAd method)* |
| [`UserFilterContainer.kt`](app/src/main/java/apex/browser/adblock/UserFilterContainer.kt) | `UnifiedFilterResponse`, `UserFilterContainer` | Container indexing user filters by page-domain tag and returning the most specific match per uBlock dynamic-filtering precedence. *(Comparator ordering is flagged with a TODO: may not match uBo's documented precedence)* |

#### `apex.browser.adblock.parser`

| File | Symbols | Purpose |
|---|---|---|
| [`HostsFileParser.kt`](app/src/main/java/apex/browser/adblock/parser/HostsFileParser.kt) | `HostsFileParser` | Single-threaded parser turning hosts-file lines into Host domain entries, stripping local IPs, comments, tabs and localhost. |

#### `jp.hazuki.yuzubrowser.adblock`

| File | Symbols | Purpose |
|---|---|---|
| [`AdBlock.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/AdBlock.kt) | `getContentType`, `getFilterType`, `otherIfNone` | Extension functions classifying a WebResourceRequest into ad-block content-type bitmasks from scheme, Accept header, extension and page URI. *(hot path: runs per intercepted request and imports apex.browser.adblock.AbpBlockerManager helpers)* |
| [`EmptyInputStream.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/EmptyInputStream.kt) | `EmptyInputStream` | Minimal InputStream whose read() always returns -1, used as an empty response body. *(vendored YuzuBrowser code; separate from the private nested EmptyInputStream in filter/mining/MiningProtector.kt)* |

#### `jp.hazuki.yuzubrowser.adblock.core`

| File | Symbols | Purpose |
|---|---|---|
| [`AbpLoader.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/core/AbpLoader.kt) | `AbpLoader` | Loads enabled ABP filter-list and element-hiding files from disk into Kotlin sequences of parsed filters. *(swallows IOException per list so one corrupt file does not abort loading)* |
| [`ContentRequest.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/core/ContentRequest.kt) | `ContentRequest`, `Uri`, `lowercase` | Data class describing one filterable request (url, page host, type, third-party flag, headers, method, tags) plus the TYPE_ bitmask constants. *(the private Uri.lowercase() extension normalises authority/path/query for matching)* |
| [`CosmeticFiltering.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/core/CosmeticFiltering.kt) | `CosmeticFiltering`, `loadScript` | Resolves element-hiding rules for a page URL and builds the JavaScript snippet that removes the matching selectors, with a one-entry URL cache. *(used by AbpBlockerManager as the element blocker; returns null when the URL is disabled or no rule matches)* |
| [`Extensions.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/core/Extensions.kt) | `findAll` | Extension function collecting all regex matches of a Matcher into a mutable list of match strings. *(unlike the standard Kotlin findall, returns the whole match (group()) not the groups)* |
| [`FilterContainer.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/core/FilterContainer.kt) | `FilterContainer`, `addWithTag`, `getAll` | Tag-keyed filter store with domain-suffix matching and a domainOnly fast path, the core lookup structure for blocking rules. *(plusAssign and filters() are documented as test-only helpers)* |

#### `jp.hazuki.yuzubrowser.adblock.filter`

| File | Symbols | Purpose |
|---|---|---|
| [`ContentFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/ContentFilter.kt) | `ContentFilter` | Interface every parsed rule implements: type bits, domain map, third-party policy, next-chain link and isMatch(request) for the matching stage. |
| [`FilterUtils.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/FilterUtils.kt) | `escapeRegexSymbols`, `toByteArray`, `toLong`, `LengthException` | Internal byte-array converters (Int/Long/short, little-endian) and a regex-symbol escaper used by the filter cache serialization. |

#### `jp.hazuki.yuzubrowser.adblock.filter.abp`

| File | Symbols | Purpose |
|---|---|---|
| [`AbpFilterDecoder.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/abp/AbpFilterDecoder.kt) | `AbpFilterDecoder` | Parses an ABP/uBlock filter list line by line, turning each rule into a UnifiedFilter filed under allow, deny, modify or important. *(vendored from YuzuBrowser; the biggest file in the unit and the only place filter-list text syntax is understood)* |
| [`AbpUtils.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/abp/AbpUtils.kt) | `getFilterFile`, `ABP_PREFIX_DENY`, `ABP_PREFIX_BADFILTER`, `MODIFY_PREFIX_REDIRECT` | Defines the per-list file prefixes (deny, allow, element, modify, badfilter) and resolves a list's cache file for an entity. |

#### `jp.hazuki.yuzubrowser.adblock.filter.mining`

| File | Symbols | Purpose |
|---|---|---|
| [`MiningProtector.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/mining/MiningProtector.kt) | `MiningProtector` | Entirely commented-out legacy crypto-mining host/URL block list; contributes no compiled code and is never referenced. *(dead code - the whole class body sits inside a /* */ block; kept only as a reference)* |

#### `jp.hazuki.yuzubrowser.adblock.filter.unified`

| File | Symbols | Purpose |
|---|---|---|
| [`ArrayDomainMap.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/ArrayDomainMap.kt) | `ArrayDomainMap` | DomainMap backed by SimpleArrayMap: resolves include/exclude per host with subdomain walk-up and optional wildcard matching. |
| [`ContainsFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/ContainsFilter.kt) | `ContainsFilter` | Unified filter that matches when the whole URL string contains its pattern. |
| [`ContainsHostFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/ContainsHostFilter.kt) | `ContainsHostFilter` | Unified filter that matches when the URL host contains its pattern, falling back to the full URL when there is no host. *(only reconstructed from the on-disk cache; AbpFilterDecoder never emits it)* |
| [`DomainMap.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/DomainMap.kt) | `DomainMap`, `matchWildcard` | Interface for a rule's domain include/exclude list plus the shared wildcard matching helper that consults the public-suffix list. |
| [`EndWithFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/EndWithFilter.kt) | `EndWithFilter` | Unified filter matching when the pattern occurs at the end of the URL or is followed by a separator character. |
| [`HostFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/HostFilter.kt) | `HostFilter` | Unified filter matching only when the URL host equals its pattern exactly; used for user rules and cache loading. *(internal; built by AbpUserRules/UserRulesDatabase and FilterReader rather than by the list decoder)* |
| [`ModifyFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/ModifyFilter.kt) | `ModifyFilter`, `RemoveparamFilter`, `RedirectFilter`, `getRemoveparamFilter` | Models $redirect/$removeparam/$removeheader modifiers, their header allow-lists, and the literal-vs-regex removeparam factory. |
| [`PatternMatchFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/PatternMatchFilter.kt) | `PatternMatchFilter` | Unified filter running a hand-written matcher for ABP patterns with wildcards, ^ separators and \|\| domain anchors. *(hot path - runs per request for every pattern rule that survives tag filtering)* |
| [`RegexFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/RegexFilter.kt) | `RegexFilter` | Unified filter matching a JVM regex over the whole URL, compiled case-insensitively when the rule is ignore-case. |
| [`RegexHostFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/RegexHostFilter.kt) | `RegexHostFilter` | Unified filter matching a JVM regex against the URL host, falling back to the full URL when the host is null. |
| [`SingleDomainMap.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/SingleDomainMap.kt) | `SingleDomainMap` | DomainMap holding one $domain= entry, matching the domain itself, its subdomains, or a wildcard TLD form. |
| [`StartEndFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/StartEndFilter.kt) | `StartEndFilter` | Unified filter requiring the pattern to start a domain inside the URL's scheme-specific part and end at a separator. |
| [`StartsWithFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/StartsWithFilter.kt) | `StartsWithFilter` | Unified filter matching when the pattern appears at the start of a domain in the URL's scheme-specific part. |
| [`Tag.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/Tag.kt) | `Tag` | Derives 3+ character indexing tags from URLs and from filter patterns so rules can be looked up by tag. *(hot path - Tag.create runs per request; tags are cached on disk by FilterWriter for a 20-50% faster load)* |
| [`Unified.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/Unified.kt) | `writeFilter`, `getFilterDir`, `writeVariableInt`, `readVariableInt` | Shared filter-type constants, on-disk cache headers, the filter directory helper and variable-length int stream helpers. |
| [`UnifiedFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/UnifiedFilter.kt) | `UnifiedFilter` | Abstract base of all unified filters: content-type, third-party and domain gating around a subclass check(url), plus equality. *(hot path - isMatch is the per-request entry point; case sensitivity is delegated to FilterContainer)* |
| [`UnifiedFilterInfo.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/UnifiedFilterInfo.kt) | `UnifiedFilterInfo` | Plain holder for a filter list's metadata: title, home page, last update, expiry, version and redirect URL. |
| [`UnifiedFilterSet.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/UnifiedFilterSet.kt) | `UnifiedFilterSet`, `FilterMap` | Result of decoding a list: metadata, element/allowlist filters and the FilterMap of UnifiedFilters keyed by list prefix. |

#### `jp.hazuki.yuzubrowser.adblock.filter.unified.element`

| File | Symbols | Purpose |
|---|---|---|
| [`ElementContainer.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/element/ElementContainer.kt) | `ElementContainer`, `removeEffectiveTld` | Tag-indexed hash store of element-hiding filters that resolves which filters apply to a page host. |
| [`ElementFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/element/ElementFilter.kt) | `ElementFilter` | Abstract element-hiding rule holding domain, hide/not flags and CSS selector, chained via next for tag collisions. |
| [`PlaneElementFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/element/PlaneElementFilter.kt) | `PlaneElementFilter` | Element filter matching when the page domain equals or ends with its domain, including the generic empty domain. |
| [`TldRemovedElementFilter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/element/TldRemovedElementFilter.kt) | `TldRemovedElementFilter` | Element filter matched against the effective-TLD-stripped host so one rule can apply across any TLD. |

#### `jp.hazuki.yuzubrowser.adblock.filter.unified.io`

| File | Symbols | Purpose |
|---|---|---|
| [`ElementReader.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/io/ElementReader.kt) | `ElementReader` | Reads the binary element-filter cache back into Plane/TldRemoved element filters after verifying its header. |
| [`ElementWriter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/io/ElementWriter.kt) | `ElementWriter` | Writes the element-filter cache: header, count, then type, hide/not flags, domain and selector per filter. |
| [`FilterReader.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/io/FilterReader.kt) | `FilterReader` | Deserializes the binary unified-filter cache, rebuilding each filter subclass with its DomainMap and modify part. |
| [`FilterWriter.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/filter/unified/io/FilterWriter.kt) | `FilterWriter` | Serializes unified filters to the binary cache, storing their precomputed tags and a compact form for simple domain rules. *(its cached tags are what Tag.createBest would otherwise recompute at every load)* |

#### `jp.hazuki.yuzubrowser.adblock.repository.abp`

| File | Symbols | Purpose |
|---|---|---|
| [`AbpDao.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/repository/abp/AbpDao.kt) | `AbpDao`, `ABP_DEFAULT_ENTITIES`, `ABP_ENTITY_EASYLIST` | SharedPreferences-backed DAO for the user's ABP block-list entities (getAll/update/delete) plus the built-in default lists. *(Storage is a StringSet in prefs 'ad_block_settings' kept sorted by entityId; delete() also calls AbpListUpdater.removeFiles)* |
| [`AbpEntity.kt`](app/src/main/java/jp/hazuki/yuzubrowser/adblock/repository/abp/AbpEntity.kt) | `AbpEntity`, `abpEntityFromString` | Model of one ad-block list (id, url, title, update timestamps, expiry, enabled) with delimiter-based toString/parse round-trip. *(equals/hashCode compare entityId only; abpEntityFromString returns null unless the string has exactly 10 '§§'-separated fields)* |

### Content features

*Built-in pages, injected JS, userscripts, icons and favicons.*

#### `apex.browser.favicon`

| File | Symbols | Purpose |
|---|---|---|
| [`FaviconModel.kt`](app/src/main/java/apex/browser/favicon/FaviconModel.kt) | `FaviconModel`, `faviconForUrl`, `cacheFaviconForUrl`, `getFaviconCacheFile` | RxJava singleton model that resolves, memory/disk-caches and themes favicons, generating inverted variants for dark themes. *(Cache files are keyed by host hash, with a separate 'ondark-' PNG variant)* |
| [`UriExtensions.kt`](app/src/main/java/apex/browser/favicon/UriExtensions.kt) | `toValidUri`, `ValidUri` | Extension function and data class that turn an Android Uri into a ValidUri only when scheme and host are both non-blank. *(File uses @file:JvmName("FaviconUtils"))* |

#### `apex.browser.html`

| File | Symbols | Purpose |
|---|---|---|
| [`HtmlPageFactory.kt`](app/src/main/java/apex/browser/html/HtmlPageFactory.kt) | `HtmlPageFactory`, `buildPage` | Interface for factories that build a local HTML page and emit its file URL as an RxJava Single. |
| [`ListPageReader.kt`](app/src/main/java/apex/browser/html/ListPageReader.kt) | `ListPageReader`, `provideHtml` | Mezzanine @FileStream interface exposing the shared list page HTML template as a compile-time string. *(Backed by src/main/html/list.html)* |

#### `apex.browser.html.bookmark`

| File | Symbols | Purpose |
|---|---|---|
| [`BookmarkPageFactory.kt`](app/src/main/java/apex/browser/html/bookmark/BookmarkPageFactory.kt) | `BookmarkPageFactory`, `buildPage`, `construct`, `cacheIcon` | RxJava HtmlPageFactory generating one themed bookmarks HTML file per folder and returning the root page URL. *(Also used as the app's default home page; caches folder/default icons)* |
| [`BookmarkPageReader.kt`](app/src/main/java/apex/browser/html/bookmark/BookmarkPageReader.kt) | `BookmarkPageReader`, `provideHtml` | Mezzanine @FileStream interface exposing the bookmarks HTML template as a compile-time string. *(Backed by src/main/html/bookmarks.html)* |
| [`BookmarkViewModel.kt`](app/src/main/java/apex/browser/html/bookmark/BookmarkViewModel.kt) | `BookmarkViewModel` | Plain data class holding a bookmark row's title, URL and light/dark icon URLs for HTML page rendering. |

#### `apex.browser.html.download`

| File | Symbols | Purpose |
|---|---|---|
| [`DownloadPageFactory.kt`](app/src/main/java/apex/browser/html/download/DownloadPageFactory.kt) | `DownloadPageFactory`, `buildPage`, `FILENAME` | RxJava HtmlPageFactory rendering the downloads list into a cached downloads.html file and returning its file URL. |

#### `apex.browser.html.history`

| File | Symbols | Purpose |
|---|---|---|
| [`HistoryPageFactory.kt`](app/src/main/java/apex/browser/html/history/HistoryPageFactory.kt) | `HistoryPageFactory`, `buildPage`, `deleteHistoryPage` | RxJava HtmlPageFactory building the themed last-100-history HTML page plus a Completable deleting the cached file. |

#### `apex.browser.html.homepage`

| File | Symbols | Purpose |
|---|---|---|
| [`HomePageFactory.kt`](app/src/main/java/apex/browser/html/homepage/HomePageFactory.kt) | `HomePageFactory`, `buildPage`, `createHomePage` | RxJava HtmlPageFactory rendering the themed home page with the current search engine and writing homepage.html. |
| [`HomePageReader.kt`](app/src/main/java/apex/browser/html/homepage/HomePageReader.kt) | `HomePageReader`, `provideHtml` | Mezzanine @FileStream interface exposing the homepage HTML template as a compile-time string. *(Backed by src/main/html/homepage.html)* |

#### `apex.browser.html.incognito`

| File | Symbols | Purpose |
|---|---|---|
| [`IncognitoPageFactory.kt`](app/src/main/java/apex/browser/html/incognito/IncognitoPageFactory.kt) | `IncognitoPageFactory`, `buildPage`, `createIncognitoPage` | RxJava HtmlPageFactory rendering the themed incognito page with the search-engine base URL into private.html. |
| [`IncognitoPageReader.kt`](app/src/main/java/apex/browser/html/incognito/IncognitoPageReader.kt) | `IncognitoPageReader`, `provideHtml` | Mezzanine @FileStream interface exposing the incognito page HTML template as a compile-time string. *(Backed by src/main/html/private.html)* |

#### `apex.browser.html.jsoup`

| File | Symbols | Purpose |
|---|---|---|
| [`JsoupExtensions.kt`](app/src/main/java/apex/browser/html/jsoup/JsoupExtensions.kt) | `parse`, `andBuild`, `body`, `tag` | Inline Jsoup DSL extension functions for parsing and building the browser's local HTML pages. *(Shared by every HtmlPageFactory)* |

#### `apex.browser.icon`

| File | Symbols | Purpose |
|---|---|---|
| [`TabCountView.kt`](app/src/main/java/apex/browser/icon/TabCountView.kt) | `TabCountView`, `updateCount`, `onDraw` | Custom View drawing the tab count inside an optional rounded border, showing an infinity glyph above 999. |

#### `apex.browser.js`

| File | Symbols | Purpose |
|---|---|---|
| [`BlobDownload.kt`](app/src/main/java/apex/browser/js/BlobDownload.kt) | `BlobDownload` | Mezzanine @FileStream interface exposing the BlobDownload.js asset that fetches blob: URLs and posts them back as base64 data URLs. |
| [`BlobHook.kt`](app/src/main/java/apex/browser/js/BlobHook.kt) | `BlobHook` | Mezzanine @FileStream interface exposing BlobHook.js, which patches URL.createObjectURL to keep Blob references alive after page revocation. |
| [`InvertPage.kt`](app/src/main/java/apex/browser/js/InvertPage.kt) | `InvertPage` | Mezzanine @FileStream interface exposing InvertPage.js, the injected script that inverts the colors of the rendered page. |
| [`NestedScrollDetect.kt`](app/src/main/java/apex/browser/js/NestedScrollDetect.kt) | `NestedScrollDetect` | Mezzanine @FileStream interface exposing NestedScrollDetect.js, which reports nested scrollable touch targets to the _fulgurisScroll JS interface. |
| [`SetMetaViewport.kt`](app/src/main/java/apex/browser/js/SetMetaViewport.kt) | `SetMetaViewport` | Mezzanine @FileStream interface exposing SetMetaViewport.js, the script that rewrites the HTML meta viewport to enable desktop mode. |
| [`TextReflow.kt`](app/src/main/java/apex/browser/js/TextReflow.kt) | `TextReflow` | Mezzanine @FileStream interface exposing TextReflow.js, the script that forces text reflow in the page. |
| [`ThemeColor.kt`](app/src/main/java/apex/browser/js/ThemeColor.kt) | `ThemeColor` | Mezzanine @FileStream interface exposing ThemeColor.js, which observes theme-color and color-scheme meta tags and reports them via console messages. |

#### `apex.browser.userscript`

| File | Symbols | Purpose |
|---|---|---|
| [`UserScript.kt`](app/src/main/java/apex/browser/userscript/UserScript.kt) | `UserScript`, `RunAt`, `extractMetadata`, `loadIcon` | Data model for a userscript: metadata, RunAt injection timing, @match/@include/@exclude URL matching, header parsing and icon loading. *(Header parsing has a simpler duplicate in UserScriptManager's private extractMetadata)* |
| [`UserScriptManager.kt`](app/src/main/java/apex/browser/userscript/UserScriptManager.kt) | `UserScriptManager` | Hilt @Singleton repository for installed userscripts: install, delete, enable/disable, metadata parsing, URL matching and injection code. *(Live implementation injected into WebPageClient and the extension settings screens; owns its own "userscripts" SharedPreferences)* |

#### `apex.browser.userscripts`

| File | Symbols | Purpose |
|---|---|---|
| [`UserScriptsManager.kt`](app/src/main/java/apex/browser/userscripts/UserScriptsManager.kt) | `UserScriptsManager`, `UserScript`, `getCombinedEnabledScripts` | Hilt @Singleton wrapping a userscripts folder and injected SharedPreferences: list, install, delete, toggle and combine enabled scripts. *(No references outside this file - superseded by apex.browser.userscript.UserScriptManager; its nested UserScript class shadows the other package's model)* |

### Platform & services

*OS integration: permissions, notifications, networking, TLS, locale.*

#### `apex.browser.constant`

| File | Symbols | Purpose |
|---|---|---|
| [`Constants.kt`](app/src/main/java/apex/browser/constant/Constants.kt) | `Schemes`, `Hosts`, `Uris`, `PrefKeys` | Top-level constants: hardcoded user agents, http/file schemes, fulguris:// and about: URIs, preference keys and text encodings. |

#### `apex.browser.device`

| File | Symbols | Purpose |
|---|---|---|
| [`BuildInfo.kt`](app/src/main/java/apex/browser/device/BuildInfo.kt) | `BuildInfo`, `BuildType` | Data class carrying the current build's BuildType, together with the DEBUG/RELEASE enum itself. |
| [`ScreenSize.kt`](app/src/main/java/apex/browser/device/ScreenSize.kt) | `ScreenSize` | @Reusable injected device model exposing isTablet() by testing the configuration screenLayout size mask against XLARGE. |

#### `apex.browser.enums`

| File | Symbols | Purpose |
|---|---|---|
| [`HeaderInfo.kt`](app/src/main/java/apex/browser/enums/HeaderInfo.kt) | `HeaderInfo` | IntEnum preference choosing what a header shows: full URL, short URL, domain, title, session or app name. *(Enum values and class name are persisted/referenced as strings in preferences and resources)* |
| [`IncomingUrlAction.kt`](app/src/main/java/apex/browser/enums/IncomingUrlAction.kt) | `IncomingUrlAction` | IntEnum preference defining per-domain handling of incoming URLs: new tab, incognito tab, block or ask. |
| [`IncomingViewAction.kt`](app/src/main/java/apex/browser/enums/IncomingViewAction.kt) | `IncomingViewAction` | IntEnum preference defining how VIEW intents from other apps are handled: new tab, incognito tab or select browser. |
| [`LayerType.kt`](app/src/main/java/apex/browser/enums/LayerType.kt) | `LayerType` | IntEnum preference wrapping Android View layer types (none, software, hardware) so rendering mode is selectable in settings. |
| [`LogLevel.kt`](app/src/main/java/apex/browser/enums/LogLevel.kt) | `LogLevel` | IntEnum preference mapping android.util.Log levels from verbose to assert, used to configure logging such as third-party site handling. *(Class name is referenced as a string in resources)* |

#### `apex.browser.locale`

| File | Symbols | Purpose |
|---|---|---|
| [`LocaleUtils.java`](app/src/main/java/apex/browser/locale/LocaleUtils.java) | `LocaleUtils`, `requestedLocale`, `updateLocale`, `parseLocaleCode` | Static locale utility (from Mozilla Focus) parsing a locale code and applying it to the JVM default locale and a Context's Resources configuration. |

#### `apex.browser.network`

| File | Symbols | Purpose |
|---|---|---|
| [`NetworkConnectivityModel.kt`](app/src/main/java/apex/browser/network/NetworkConnectivityModel.kt) | `NetworkConnectivityModel`, `connectivity` | Hilt @Reusable model exposing an RxJava Observable<Boolean> of connectivity changes built from a CONNECTIVITY_CHANGE BroadcastReceiverObservable. |
| [`NetworkEngine.kt`](app/src/main/java/apex/browser/network/NetworkEngine.kt) | `NetworkEngine` | Interface for pluggable network engines used in shouldInterceptRequest: id/displayName, handleRequest, cookie handling, cache stats. |
| [`NetworkEngineHttpUrlConnection.kt`](app/src/main/java/apex/browser/network/NetworkEngineHttpUrlConnection.kt) | `NetworkEngineHttpUrlConnection` | NetworkEngine implementation that serves intercepted requests with java.net.HttpURLConnection, delegating failures back to WebView and using no cache. *(Documented as not working with YouTube; HTTP/1.1 only)* |
| [`NetworkEngineManager.kt`](app/src/main/java/apex/browser/network/NetworkEngineManager.kt) | `NetworkEngineManager` | Hilt @Singleton manager registering the WebView, OkHttp and HttpURLConnection engines, listing them for settings and selecting the user's engine. |
| [`NetworkEngineOkHttp.kt`](app/src/main/java/apex/browser/network/NetworkEngineOkHttp.kt) | `NetworkEngineOkHttp` | NetworkEngine implementation routing intercepted requests through a lazily built OkHttp client with a preference-sized disk cache. *(Client is recreated (recreateClient) when the cache-size preference changes)* |
| [`NetworkEngineWebView.kt`](app/src/main/java/apex/browser/network/NetworkEngineWebView.kt) | `NetworkEngineWebView` | Default NetworkEngine whose handleRequest returns null so WebView's built-in networking handles all requests. |

#### `apex.browser.notifications`

| File | Symbols | Purpose |
|---|---|---|
| [`IncognitoNotification.kt`](app/src/main/java/apex/browser/notifications/IncognitoNotification.kt) | `IncognitoNotification` | Notification helper owning its channel and showing/updating an ongoing incognito-tabs-count notification that opens IncognitoActivity. |

#### `apex.browser.permissions`

| File | Symbols | Purpose |
|---|---|---|
| [`Permissions.java`](app/src/main/java/apex/browser/permissions/Permissions.java) | `Permissions` | Enum of permission states (GRANTED, DENIED, NOT_FOUND) supplementing PackageManager's granted/denied model for absent permissions. |
| [`PermissionsManager.java`](app/src/main/java/apex/browser/permissions/PermissionsManager.java) | `PermissionsManager` | Process-wide singleton (reflection over Manifest.permission) that requests runtime permissions and notifies pending PermissionsResultActions. *(Third-party style helper (Anthony Restaino) kept from the original Lightning codebase)* |
| [`PermissionsResultAction.java`](app/src/main/java/apex/browser/permissions/PermissionsResultAction.java) | `PermissionsResultAction` | Abstract onGranted/onDenied callback that PermissionsManager completes on a chosen Looper once every requested permission has resolved. |

#### `apex.browser.ssl`

| File | Symbols | Purpose |
|---|---|---|
| [`SslDialog.kt`](app/src/main/java/apex/browser/ssl/SslDialog.kt) | `showSslDialog` | Activity extension function opening a BrowserDialog of SSL certificate details (issuer, subject, dates, algorithm, OID) with tap-to-copy. *(Certificate algorithm/OID rows appear only on API 29+; clipboard comes from a Hilt entry point)* |
| [`SslIcon.kt`](app/src/main/java/apex/browser/ssl/SslIcon.kt) | `createSslDrawableForState`, `getSslIconRes` | Context extension functions mapping an SslState to the padlock drawable or drawable resource id shown in the toolbar. |
| [`SslState.kt`](app/src/main/java/apex/browser/ssl/SslState.kt) | `SslState` | Sealed class enumerating the four SSL states (None, Valid, Insecure, Invalid) driving the address-bar padlock. *(Invalid's KDoc documents an sslError parameter the object does not carry)* |

### Dependency injection

*Hilt modules and entry points.*

#### `apex.browser.di`

| File | Symbols | Purpose |
|---|---|---|
| [`AppBindsModule.kt`](app/src/main/java/apex/browser/di/AppBindsModule.kt) | `AppBindsModule` | Hilt @Binds module mapping database implementations and DelegatingExitCleanup to their repository interfaces in the SingletonComponent. |
| [`AppModule.kt`](app/src/main/java/apex/browser/di/AppModule.kt) | `AppModule`, `UserPrefs`, `MainScheduler`, `SuggestionsClient` | Hilt @Provides module for BuildInfo, system services, shared prefs, RxJava schedulers, the suggestions OkHttp client and Mezzanine JS readers. *(also declares the @Qualifier annotations used across the DI graph)* |
| [`DiExtensions.kt`](app/src/main/java/apex/browser/di/DiExtensions.kt) | `configPrefs`, `updateConfigPrefs` | Context extensions configPrefs and updateConfigPrefs() that resolve and load the current configuration's preferences (JvmName Injector). *(updateConfigPrefs scans the app's shared_prefs directory for files with Config.filePrefix)* |
| [`EntryPoint.kt`](app/src/main/java/apex/browser/di/EntryPoint.kt) | `HiltEntryPoint` | Hilt @EntryPoint interface exposing singleton injectables (repositories, schedulers, JS readers, models) to code outside the DI graph. |

### Dialogs & UI utilities

*Dialogs, widgets-without-a-home and view extensions.*

#### `apex.browser.dialog`

| File | Symbols | Purpose |
|---|---|---|
| [`BrowserDialog.kt`](app/src/main/java/apex/browser/dialog/BrowserDialog.kt) | `BrowserDialog` | Static helper object that builds and shows Material alert dialogs: item lists, tabbed pager dialogs, edit-text and positive/negative prompts. *(Shared dialog entry point used by activities, settings fragments and WebPageChromeClient)* |
| [`DialogItem.kt`](app/src/main/java/apex/browser/dialog/DialogItem.kt) | `DialogItem` | Model of one dialog row holding icon, colour tint, title resource, secondary text, visibility flag and click callback. |
| [`DialogTab.kt`](app/src/main/java/apex/browser/dialog/DialogTab.kt) | `DialogTab` | Model of one tab inside a tabbed dialog: icon, title resource or dynamic text, visibility flag and its list of DialogItems. |
| [`LightningDialogBuilder.kt`](app/src/main/java/apex/browser/dialog/LightningDialogBuilder.kt) | `LightningDialogBuilder`, `NewTab`, `showLongPressLinkImageDialog`, `showAddBookmarkDialog` | Hilt @Reusable builder of long-press menus and dialogs for bookmarks, folders, history and links, wiring repository writes through RxJava. *(Mixes bookmark, folder, history, download and link/image dialog flows; database work is scheduled on injected database/main schedulers)* |
| [`TabsPagerAdapter.kt`](app/src/main/java/apex/browser/dialog/TabsPagerAdapter.kt) | `TabsPagerAdapter` | ViewPager PagerAdapter inflating each DialogTab as a RecyclerView of its visible DialogItems and dismissing the dialog on item click. |

### Utilities

*Pure-ish helpers used across the app.*

#### `apex.browser.extensions`

| File | Symbols | Purpose |
|---|---|---|
| [`ActivityExtensions.kt`](app/src/main/java/apex/browser/extensions/ActivityExtensions.kt) | `snackbar`, `makeSnackbar`, `setStatusBarIconsColor`, `setTaskLabel` | Activity/Window extension functions showing snackbars, setting status-bar icon colour and task label, and applying system-bar window insets. *(snackbar falls back to android.R.id.content when web_view_frame is absent)* |
| [`AlertDialogExtensions.kt`](app/src/main/java/apex/browser/extensions/AlertDialogExtensions.kt) | `withSingleChoiceItems`, `launch`, `doOnShow` | MaterialAlertDialogBuilder extensions for single-choice lists and a launch() helper that patches a Material dialog gap, plus Dialog.doOnShow. |
| [`AnyExtensions.kt`](app/src/main/java/apex/browser/extensions/AnyExtensions.kt) | `ihc`, `ihs` | Extension properties exposing any object's identity hash code and its hex string form for logging multi-instance objects. |
| [`BitmapExtensions.kt`](app/src/main/java/apex/browser/extensions/BitmapExtensions.kt) | `pad`, `desaturate`, `invert`, `isInvalid` | Bitmap extension helpers desaturating and inverting favicons and validating them before use with Palette. *(pad() is disabled and returns this unchanged; desaturate() runs a cached Paint/filter)* |
| [`CanvasExtensions.kt`](app/src/main/java/apex/browser/extensions/CanvasExtensions.kt) | `drawTrapezoid` | Canvas extension drawing the trapezoid background used by the horizontal tab strip, with optional gradient shadow. |
| [`ClipboardManagerExtensions.kt`](app/src/main/java/apex/browser/extensions/ClipboardManagerExtensions.kt) | `copyToClipboard` | ClipboardManager extension copying text as a plain-text clip with a label defaulting to "URL". |
| [`CloseableExtensions.kt`](app/src/main/java/apex/browser/extensions/CloseableExtensions.kt) | `safeUse` | Inline safeUse extension closing a Closeable and absorbing/logging any throwable, returning null on failure. |
| [`ContextExtensions.kt`](app/src/main/java/apex/browser/extensions/ContextExtensions.kt) | `dimen`, `color`, `configId`, `openBrowserChooser` | Context extension helpers for dimens/colours/drawables, toasts, theme checks, locale, per-configuration settings id and the browser chooser. *(configId builds the per-orientation/rotation/smallest-width preference file prefix)* |
| [`ContextUtils.java`](app/src/main/java/apex/browser/extensions/ContextUtils.java) | `ContextUtils`, `getText` | Java static utility rendering a string resource with HTML markup and variable interpolation via HtmlCompat. *(kept in Java because varargs would not work as wanted in Kotlin; called from ContextExtensions.getText)* |
| [`CursorExtensions.kt`](app/src/main/java/apex/browser/extensions/CursorExtensions.kt) | `map`, `useMap`, `firstOrNullMap` | Cursor extension functions mapping query rows into a List or the first row value, optionally closing the cursor. |
| [`DrawableExtensions.kt`](app/src/main/java/apex/browser/extensions/DrawableExtensions.kt) | `tint`, `drawableForState`, `toBitmap` | Drawable extension functions tinting via SRC_IN, looking up StateListDrawable state drawables by reflection and converting to a bitmap. *(reflection on private StateListDrawable methods (getStateDrawableIndex/getStateDrawable))* |
| [`FloatExtensions.kt`](app/src/main/java/apex/browser/extensions/FloatExtensions.kt) | `px`, `dp` | Float extension properties converting values between dp and px using the system display metrics. |
| [`IntExtensions.kt`](app/src/main/java/apex/browser/extensions/IntExtensions.kt) | `px`, `dp` | Int extension properties converting values between dp and px using the system display metrics. |
| [`IntentExtensions.kt`](app/src/main/java/apex/browser/extensions/IntentExtensions.kt) | `log` | Intent extension logging action, data, type, categories, component, package, flags and every extra for debugging. |
| [`JSONArrayExtensions.kt`](app/src/main/java/apex/browser/extensions/JSONArrayExtensions.kt) | `map` | JSONArray extension mapping each element through a transform into a List of a new type. |
| [`ObservableExtensions.kt`](app/src/main/java/apex/browser/extensions/ObservableExtensions.kt) | `filterInstance`, `onIOExceptionResumeNext` | RxJava helper extensions narrowing an Observable to instances of a type and resuming a Single on IOException. |
| [`PermissionRequestExtensions.kt`](app/src/main/java/apex/browser/extensions/PermissionRequestExtensions.kt) | `requiredPermissions` | WebView PermissionRequest extension mapping requested resources (audio/video capture) to the Android manifest permissions they require. |
| [`PreferenceExtensions.kt`](app/src/main/java/apex/browser/extensions/PreferenceExtensions.kt) | `findPreference`, `setOnPreferenceLongClickListener` | PreferenceGroup extensions finding a preference by the fragment class it points to, without using preference ids. *(setOnPreferenceLongClickListener is an empty no-op stub)* |
| [`PreferenceFragmentCompat.kt`](app/src/main/java/apex/browser/extensions/PreferenceFragmentCompat.kt) | `find`, `flash`, `requestFocusOnPreference` | PreferenceFragmentCompat extensions to find a preference by key, ripple-flash its row and move D-pad focus onto it. *(flattened adapter-position helpers keep TV focus on a row after it rebinds)* |
| [`SnackbarExtensions.kt`](app/src/main/java/apex/browser/extensions/SnackbarExtensions.kt) | `addAction`, `setIcon` | Snackbar extensions adding extra action buttons from a layout and setting a theme-tinted compound-drawable icon. |
| [`StackExtensions.kt`](app/src/main/java/apex/browser/extensions/StackExtensions.kt) | `popIfNotEmpty` | Stack extension popping the top element or returning null when the stack is empty. |
| [`StringBuilderExtensions.kt`](app/src/main/java/apex/browser/extensions/StringBuilderExtensions.kt) | `inlineReplace`, `inlineTrim`, `stringEquals`, `substringToBuilder` | StringBuilder extension helpers for in-place replace, char lookup, trim, equality with a String and substring copies. |
| [`StringExtensions.kt`](app/src/main/java/apex/browser/extensions/StringExtensions.kt) | `reverseDomainName`, `topPrivateDomain`, `originToDomain` | String extension properties for reversed domain names, OkHttp-based eTLD+1 extraction and origin-URL-to-domain conversion. |
| [`UriExtensions.kt`](app/src/main/java/apex/browser/extensions/UriExtensions.kt) | `fileName` | Uri extension property resolving a file display name from the content resolver, falling back to the last path segment. *(uses the global app.contentResolver; only meaningful for content:// provider Uris)* |
| [`ViewExtensions.kt`](app/src/main/java/apex/browser/extensions/ViewExtensions.kt) | `captureBitmap`, `smoothScrollToPositionEx`, `findViewByType`, `isVirtualKeyboardVisible` | View/RecyclerView/DrawerLayout extension helpers for layout callbacks, bitmap capture, smooth scroll, gravity, tooltips, focus and keyboard visibility. *(grab-bag of View helpers; isVirtualKeyboardVisible uses a hidden-API reflection call)* |

#### `apex.browser.utils`

| File | Symbols | Purpose |
|---|---|---|
| [`ActivityAliasManager.kt`](app/src/main/java/apex/browser/utils/ActivityAliasManager.kt) | `ActivityAliasManager` | Object enabling/disabling the Browser, Incognito and SelectBrowser activity aliases via PackageManager per the IncomingViewAction preference. *(Entry point for making Fulguris the default browser handle VIEW intents the chosen way)* |
| [`BezierEaseInterpolator.kt`](app/src/main/java/apex/browser/utils/BezierEaseInterpolator.kt) | `BezierEaseInterpolator` | Internal Interpolator implementation delegating to a cached PathInterpolatorCompat cubic-bezier easing curve (0.25, 0.1, 0.25, 1). |
| [`BrowserChooser.kt`](app/src/main/java/apex/browser/utils/BrowserChooser.kt) | `BrowserChooser` | Utility object showing a custom browser-chooser bottom sheet with a RecyclerView adapter and MRU tracking to open a URL in a chosen browser. *(484 lines; also holds private BrowserInfo/BrowserBottomSheetAdapter and MRU shared-prefs helpers)* |
| [`ClassLoaderCompat.kt`](app/src/main/java/apex/browser/utils/ClassLoaderCompat.kt) | `ClassLoaderCompat` | Legacy ClassLoader subclass kept from the package rename to fulguris, whose loadClass/findClass overrides are entirely commented out. *(Dead code: no active overrides, only KDoc and commented-out blocks)* |
| [`Color.kt`](app/src/main/java/apex/browser/utils/Color.kt) | `computeLuminance`, `foregroundColorFromBackgroundColor`, `getFilteredColor`, `htmlColor` | Top-level color helper functions: luminance, contrasting black/white foreground, average color of a downscaled bitmap and #RRGGBB formatting. |
| [`DeviceUtils.kt`](app/src/main/java/apex/browser/utils/DeviceUtils.kt) | `DeviceUtils` | Object with @JvmStatic WindowManager helpers returning the device screen width and the width currently available to the app. |
| [`DrawableUtils.java`](app/src/main/java/apex/browser/utils/DrawableUtils.java) | `DrawableUtils` | Final Java utility generating bitmaps (icon inset in a rounded square, rounded letter avatar, hashed bookmark colors) and mixing two ARGB colors. |
| [`FileNameInputFilter.kt`](app/src/main/java/apex/browser/utils/FileNameInputFilter.kt) | `FileNameInputFilter` | InputFilter for EditText fields that strips reserved filename characters and toasts how many invalid characters were removed. |
| [`FileUtils.java`](app/src/main/java/apex/browser/utils/FileUtils.java) | `FileUtils`, `writeBundleToStorage`, `readBundleFromStorage`, `writeCrashToStorage` | Final Java file-storage utility that writes, reads, renames and deletes Parcel bundles in app filesDir and stores crash logs. *(Blocking I/O; call from worker threads)* |
| [`IntentUtils.kt`](app/src/main/java/apex/browser/utils/IntentUtils.kt) | `intentForUrl`, `startActivityForUrl`, `startActivityWithFallback`, `shareUrl` | Top-level Activity extension functions building/launching intents for URLs and schemes (browser_fallback_url, Play Store fallback) and sharing a URL. *(Whole body is indented, so declaration extraction reports no top-level decls; all functions are top-level Activity extensions)* |
| [`ItemDragDropSwipeAdapter.kt`](app/src/main/java/apex/browser/utils/ItemDragDropSwipeAdapter.kt) | `ItemDragDropSwipeAdapter` | Interface a RecyclerView.Adapter implements to receive ItemTouchHelper drag-move (onItemMove) and swipe-dismiss (onItemDismiss) callbacks. |
| [`ItemDragDropSwipeHelper.kt`](app/src/main/java/apex/browser/utils/ItemDragDropSwipeHelper.kt) | `ItemDragDropSwipeHelper` | ItemTouchHelper.Callback implementation enabling long-press drag & drop and swipe-to-dismiss with a fade-out child draw. |
| [`ItemDragDropSwipeViewHolder.kt`](app/src/main/java/apex/browser/utils/ItemDragDropSwipeViewHolder.kt) | `ItemDragDropSwipeViewHolder` | Interface a RecyclerView.ViewHolder implements to be notified with onItemOperationStart/Stop while its item is dragged or swiped. |
| [`MemoryLeakUtils.java`](app/src/main/java/apex/browser/utils/MemoryLeakUtils.java) | `MemoryLeakUtils` | Reflection-based helper clearing InputMethodManager's mNextServedView (API <= M) so a destroyed Activity is not leaked. |
| [`MultiDex.kt`](app/src/main/java/apex/browser/utils/MultiDex.kt) | `installMultiDex` | Top-level function reflectively invoking androidx.multidex.MultiDex.install so the class is only needed in debug builds. |
| [`Observers.kt`](app/src/main/java/apex/browser/utils/Observers.kt) | `Observers` | Generic observer registry class holding a list of T observers with add/remove and a broadcast(Broadcaster) dispatch helper. |
| [`Option.kt`](app/src/main/java/apex/browser/utils/Option.kt) | `Option`, `value` | Sealed Option type (Some/None) with fromNullable factory and a value() extension unwrapping it to a nullable T. |
| [`Preconditions.java`](app/src/main/java/apex/browser/utils/Preconditions.java) | `Preconditions` | Final Java utility with checkNonNull throwing a RuntimeException when the given object is null. |
| [`SessionRecovery.kt`](app/src/main/java/apex/browser/utils/SessionRecovery.kt) | `SessionRecovery`, `RecoveredTab`, `recoverTabsFromSession`, `recoverTabsFromBinary` | Object recovering tab URLs and titles from corrupted session bundle files by scanning raw Parcel bytes for TAB_/URL/TITLE string patterns. *(430 lines of byte-level Parcel parsing used as a WebView-upgrade data-loss fallback)* |
| [`StyleRemovingTextWatcher.kt`](app/src/main/java/apex/browser/utils/StyleRemovingTextWatcher.kt) | `StyleRemovingTextWatcher` | TextWatcher that strips all CharacterStyle and ParagraphStyle spans in afterTextChanged, removing styling from pasted text. |
| [`ThemeUtils.kt`](app/src/main/java/apex/browser/utils/ThemeUtils.kt) | `ThemeUtils`, `getColor`, `createThemedBitmap`, `getSearchBarColor` | Object of @JvmStatic helpers resolving theme colour attributes and building themed bitmaps/vector drawables plus search-bar colours. *(getBitmapFromVectorDrawable/createThemedBitmap are used to tint toolbar and shortcut icons)* |
| [`UrlUtils.kt`](app/src/main/java/apex/browser/utils/UrlUtils.kt) | `smartUrlFilter`, `guessFileName`, `uniqueFileName`, `parseContentDispositionWithFileName` | Kotlin top-level URL/URI helpers: smart URL-vs-search filtering, internal page-URI predicates and download file-name/MIME guessing. *(smartUrlFilter is on the address-bar hot path; @file:JvmName("UrlUtils") exposes it to Java as UrlUtils)* |
| [`Utils.java`](app/src/main/java/apex/browser/utils/Utils.java) | `Utils`, `newEmailIntent`, `getDisplayDomainName`, `createShortcut` | Java static helpers: email/download-folder intents, dp to px, domain trimming, cache trim, colour mixing, bitmap sampling and home-screen shortcuts. *(Unrelated grab-bag class; createImageFile is annotated as possibly removable)* |
| [`Utils.kt`](app/src/main/java/apex/browser/utils/Utils.kt) | `adjustBottomSheet`, `fixScrollBug` | Kotlin helpers: reflection hack fixing BottomSheetDialog edge-to-edge padding and a RecyclerView stackFromEnd scroll workaround. *(Reaches into private Material components fields/methods via reflection)* |
| [`WebUtils.kt`](app/src/main/java/apex/browser/utils/WebUtils.kt) | `WebUtils`, `getCookies`, `clearCookies`, `clearHistory` | WebUtils object with WebView housekeeping: read/clear cookies, clear web storage, history and cache with recursive file deletion. |

### Vendored & compatibility

*Third-party code vendored into the app module.*

#### `acr.browser.lightning.browser.sessions`

| File | Symbols | Purpose |
|---|---|---|
| [`Session.kt`](app/src/main/java/apex/browser/browser/sessions/Session.kt) | `Session` | Parcelable data class describing a saved session: name, tab count and current flag. *(Deliberately kept in the legacy acr.browser.lightning.browser.sessions package so persisted Parcelable bundles still load)* |
| [`Session.kt`](app/src/main/java/apex/browser/utils/Session.kt) | `Session` | File declaring no active code: it only holds a commented-out legacy Session subclass left over in package acr.browser.lightning.browser.sessions. *(Legacy/dead: entire content is a block comment, kept from the acr.browser.lightning to apex.browser rename)* |

#### `okhttp3.internal.publicsuffix`

| File | Symbols | Purpose |
|---|---|---|
| [`PublicSuffix.kt`](app/src/main/java/okhttp3/internal/publicsuffix/PublicSuffix.kt) | `PublicSuffix` | Vendored OkHttp public-suffix database: lazily loads the gzipped rule list to compute eTLD+1 and suffix checks for ad-block domain matching. *(Vendored from OkHttp (okhttp3.internal) — do not edit; Fulguris-added isIncludeSuffix() has no callers in this repo)* |

---

## 6. Settings screens

The settings UI is a tree of `PreferenceFragmentCompat` screens. The list below is
built by walking `res/xml/preferences_root.xml` and following every `fragment=`
attribute into the XML that fragment loads, so it is the real navigation tree.

`AbstractSettingsFragment` is the shared base for almost every screen (it extends
`PreferenceFragmentBase` from the `:Preference` submodule); `RootSettingsFragment`
extends that base directly, and `DownloadsFragment` extends `PreferenceFragmentCompat`
directly. Each screen returns its XML from `providePreferencesXmlResource()`.
Values are read through the `preferences/` back-ends (`UserPreferences`,
`DomainPreferences`, the per-configuration flavours), never from SharedPreferences
directly.

| Settings screen | Fragment | Preference XML |
|---|---|---|
| Appearance | `DisplaySettingsFragment` | `preference_display` |
| Browser | `GeneralSettingsFragment` | `preference_general` |
| Privacy | `PrivacySettingsFragment` | `preference_privacy` |
| Domains | `DomainsSettingsFragment` | `preference_domains` |
| block_ads | `AdBlockSettingsFragment` | `preference_ad_block` |
| Extensions | `ExtensionsSettingsFragment` | `preference_extensions` |
| Backup | `BackupSettingsFragment` | `preference_backup` |
| Advanced | `AdvancedSettingsFragment` | `preference_advanced` |
| Contribute | `SponsorshipSettingsFragment` | `-` |
| About | `AboutSettingsFragment` | `preference_about` |
| preference_accept_terms | `AcceptTermsPreferenceFragment` | `preference_accept_terms` |
| preference_ad_blocker | `AdBlockerPreferenceFragment` | `preference_ad_blocker` |
| preference_configuration | `ConfigurationCustomSettingsFragment` | `preference_configuration` |
| preference_configuration | `ConfigurationSettingsFragment` | `preference_configuration` |
| preference_console | `ConsoleFragment` | `preference_console` |
| preference_cookies | `CookiesSettingsFragment` | `preference_cookies` |
| Developer | `DebugSettingsFragment` | `preference_debug` |
| preference_domain | `DomainSettingsFragment` | `preference_domain` |
| preference_domain_default | `DomainSettingsFragment` | `preference_domain_default` |
| preference_downloads | `DownloadsFragment` | `preference_downloads` |
| preference_extension | `ExtensionSettingsFragment` | `preference_extension` |
| preference_configuration | `LandscapeSettingsFragment` | `preference_configuration` |
| preference_menus | `MenusSettingsFragment` | `preference_menus` |
| preference_options | `OptionsSettingsFragment` | `preference_options` |
| preference_page_history | `PageHistorySettingsFragment` | `preference_page_history` |
| preference_configuration | `PortraitSettingsFragment` | `preference_configuration` |
| preference_sponsorship | `RedirectSponsorshipSettingsFragment` | `preference_sponsorship` |
| preference_page_request_details | `RequestFragment` | `preference_page_request_details` |
| preference_page_requests | `RequestsFragment` | `preference_page_requests` |
| preference_scrollbars | `ScrollbarsSettingsFragment` | `preference_scrollbars` |
| preference_tab | `TabSettingsFragment` | `preference_tab` |
| preference_telemetry | `TelemetryPreferenceFragment` | `preference_telemetry` |

Preference XML resources (`app/src/main/res/xml/`):

| XML | Screen title | Notable keys |
|---|---|---|
| `preference_about` | - | `pref_key_debug` |
| `preference_accept_terms` | - | - |
| `preference_ad_block` | - | `pref_key_blocklist_auto_update`, `pref_key_blocklist_auto_update_frequency`, `pref_key_modify_filters` |
| `preference_ad_blocker` | - | `ad_blocker_description` |
| `preference_advanced` | - | - |
| `preference_backup` | - | - |
| `preference_configuration` | - | `pref_key_delete` |
| `preference_console` | - | - |
| `preference_cookies` | - | `pref_key_delete_page_cookies` |
| `preference_debug` | - | - |
| `preference_display` | - | `pref_key_theme`, `pref_key_accent`, `pref_key_browser_text_size` |
| `preference_domain` | - | `pref_key_visit_domain` |
| `preference_domain_default` | - | - |
| `preference_domains` | - | - |
| `preference_downloads` | - | - |
| `preference_extension` | - | `pref_key_back`, `pref_key_extension_name`, `pref_key_extension_description`, `pref_key_extension_version`, `pref_key_extension_author`, `pref_key_extension_namespace` |
| `preference_extensions` | - | `pref_key_back` |
| `preference_general` | - | `home`, `search`, `pref_key_search_custom_image_url`, `suggestions_choice`, `suggestions_number` |
| `preference_menus` | - | - |
| `preference_options` | - | - |
| `preference_page_history` | - | - |
| `preference_page_request_details` | - | - |
| `preference_page_requests` | - | - |
| `preference_privacy` | - | - |
| `preference_scrollbars` | - | `pref_key_back` |
| `preference_sponsorship` | - | `pref_key_google_play_store` |
| `preference_tab` | - | - |
| `preference_telemetry` | - | - |
| `preferences_root` | - | - |

---

## 7. Resources

`app/src/main/res` — file counts by resource folder (locale folders collapsed).

| Folder | Files | What is in it |
|---|---|---|
| `anim` | 19 | activity + view animations |
| `anim-v21` | 1 | API-21+ variants of the animations |
| `animator` | 4 | property animators |
| `color` | 3 | colour state lists |
| `drawable` | 293 | vector icons, generated Material Symbols (`ic_*`), backgrounds |
| `font` | 5 | bundled fonts |
| `layout` | 56 | screen + row layouts (activity_main, tab rows, settings, dialogs) |
| `menu` | 2 | toolbar / overflow / context menus, including the cursor item |
| `mipmap-anydpi-v26` | 4 | launcher icons per density |
| `mipmap-hdpi` | 4 | launcher icons per density |
| `mipmap-mdpi` | 4 | launcher icons per density |
| `mipmap-xhdpi` | 4 | launcher icons per density |
| `mipmap-xxhdpi` | 4 | launcher icons per density |
| `mipmap-xxxhdpi` | 4 | launcher icons per density |
| `raw` | 2 | raw assets (e.g. the bundled ABP filter list) |
| `values` | 19 | strings, colors, dimens, styles (the theme definitions) |
| `values-night` | 3 | dark-theme overrides (colors, styles) |
| `values-v27` | 1 | API-27-specific value overrides |
| `values-<locale>` | 40 | translations — 40 locales (af-rZA, ar-rSA, bs-rBA, ca-rES, cs-rCZ, da-rDK, de-rDE, el-rGR, en-rGB, en-rUS, es-rES, fi-rFI, fr-rFR, hi-rIN, hr-rHR, hu-rHU, in-rID, it-rIT, iw-rIL, ja-rJP, ko-rKR, lt-rLT, me-rME, nl-rNL, no-rNO, pl-rPL, pt-rBR, pt-rPT, ro-rRO, ru-rRU, sat-rIN, sr-rCS, sr-rSP, sv-rSE, th-rTH, tr-rTR, uk-rUA, vi-rVN, zh-rCN, zh-rTW). Sources live in `subs/l10n`, see [L10N.md](L10N.md) |
| `xml` | 32 | preference screens (the settings tree), search engines, network security config |

---

## 8. Unit tests

`app/src/test` — 29 files of JVM/Robolectric tests (2,571 lines). The on-device suite lives in `scripts/tests/` instead (see AGENTS.md).

| File | Lines | Purpose |
|---|---|---|
| [`fulguris/Constants.kt`](app/src/test/java/fulguris/Constants.kt) | 6 | Shared test-source constant SDK_VERSION = 27, the Robolectric SDK level used by every @Config in this suite. |
| [`fulguris/TestApplication.kt`](app/src/test/java/fulguris/TestApplication.kt) | 5 | Empty Application subclass referenced as @Config(application = TestApplication) so Robolectric never boots the real app. |
| [`fulguris/TestUtils.kt`](app/src/test/java/fulguris/TestUtils.kt) | 10 | Test helper `unimplemented()` that throws NotImplementedError, used to stub anonymous test doubles like RequestFactory. |
| [`fulguris/adblock/AbpBlockerTest.kt`](app/src/test/java/fulguris/adblock/AbpBlockerTest.kt) | 1,216 | Exercises the vendored ABP/easylist decoder and AbpBlocker filtering: block/allow, $third-party, redirects, headers, removeparam, denyallow. |
| [`fulguris/adblock/AbpUserRulesTest.kt`](app/src/test/java/fulguris/adblock/AbpUserRulesTest.kt) | 30 | Tests AbpUserRules.isAllowed after allowPage(add=true): same-host page allowed, other host and subdomain not allowed. |
| [`fulguris/adblock/HostsFileParserTest.kt`](app/src/test/java/fulguris/adblock/HostsFileParserTest.kt) | 55 | Parses a hosts-file sample with HostsFileParser and asserts only real domains are emitted - comments stripped, multiple hosts split. |
| [`fulguris/adblock/NoOpAdBlockerTest.kt`](app/src/test/java/fulguris/adblock/NoOpAdBlockerTest.kt) | 21 | Asserts NoOpAdBlocker.shouldBlock returns null for an ad URL, i.e. the no-op blocker never blocks anything. |
| [`fulguris/browser/bookmark/BookmarkUiModelTest.kt`](app/src/test/java/fulguris/browser/bookmark/BookmarkUiModelTest.kt) | 23 | Asserts BookmarkUiModel.isCurrentFolderRoot() is true when currentFolder is null and false when it is set. |
| [`fulguris/database/WebPageKtTest.kt`](app/src/test/java/fulguris/database/WebPageKtTest.kt) | 31 | Tests the asFolder() extension: null/blank strings map to Bookmark.Folder.Root, other strings to a folder:// Entry. |
| [`fulguris/dialog/DialogItemTest.kt`](app/src/test/java/fulguris/dialog/DialogItemTest.kt) | 25 | Verifies DialogItem.onClick() forwards to the injected onClick lambda (Mockito verify on the mock). |
| [`fulguris/extensions/CloseableExtensionsTest.kt`](app/src/test/java/fulguris/extensions/CloseableExtensionsTest.kt) | 48 | Robolectric shell for Closeable extension tests, but its only test (safeUse swallows exception) is commented out. |
| [`fulguris/extensions/JSONArrayExtensionsTest.kt`](app/src/test/java/fulguris/extensions/JSONArrayExtensionsTest.kt) | 27 | Robolectric test asserting JSONArray.map returns the same list of ints as the source list. |
| [`fulguris/extensions/StringBuilderExtensionsTest.kt`](app/src/test/java/fulguris/extensions/StringBuilderExtensionsTest.kt) | 67 | Tests StringBuilder extensions inlineReplace, inlineTrim, stringEquals, substringToBuilder on sample strings. |
| [`fulguris/extensions/ViewExtensionsTest.kt`](app/src/test/java/fulguris/extensions/ViewExtensionsTest.kt) | 48 | Tests View.removeFromParent(): no-op without parent, parent.removeView called when a parent exists, safe on null. |
| [`fulguris/favicon/FaviconUtilsTest.kt`](app/src/test/java/fulguris/favicon/FaviconUtilsTest.kt) | 34 | Robolectric tests for Uri.toValidUri(): null for empty/scheme-less/host-less URLs, ValidUri(scheme, host) for a full URL. |
| [`fulguris/rx/BroadcastReceiverObservableTest.kt`](app/src/test/java/fulguris/rx/BroadcastReceiverObservableTest.kt) | 78 | Robolectric tests that BroadcastReceiverObservable emits matching-action broadcasts, ignores other actions, stops after dispose. |
| [`fulguris/rx/DisposableBroadcastReceiverTest.kt`](app/src/test/java/fulguris/rx/DisposableBroadcastReceiverTest.kt) | 55 | Tests BroadcastReceiverDisposable: isDisposed false initially then true, and unregisterReceiver called exactly once. |
| [`fulguris/search/suggestions/BaiduSuggestionsModelTest.kt`](app/src/test/java/fulguris/search/suggestions/BaiduSuggestionsModelTest.kt) | 56 | Mock setup for BaiduSuggestionsModel.createQueryUrl, but the only assertion test is commented out. |
| [`fulguris/search/suggestions/DuckSuggestionsModelTest.kt`](app/src/test/java/fulguris/search/suggestions/DuckSuggestionsModelTest.kt) | 52 | Mock setup for DuckSuggestionsModel query-URL generation, with the single verify test commented out. |
| [`fulguris/search/suggestions/GoogleSuggestionsModelTest.kt`](app/src/test/java/fulguris/search/suggestions/GoogleSuggestionsModelTest.kt) | 52 | Mock setup for GoogleSuggestionsModel query-URL generation, with the single verify test commented out. |
| [`fulguris/search/suggestions/NaverSuggestionsModelTest.kt`](app/src/test/java/fulguris/search/suggestions/NaverSuggestionsModelTest.kt) | 52 | Mock setup for NaverSuggestionsModel query-URL generation, with the single verify test commented out. |
| [`fulguris/settings/SettingsThemeTokensTest.kt`](app/src/test/java/fulguris/settings/SettingsThemeTokensTest.kt) | 107 | JVM test asserting every app theme base defines its own settings* palette tokens, catching a theme that silently points at another theme's colours and collapses the settings card hierarchy. |
| [`fulguris/utils/PreconditionsTest.kt`](app/src/test/java/fulguris/utils/PreconditionsTest.kt) | 15 | Asserts Preconditions.checkNonNull throws RuntimeException for null and returns normally for a non-null argument. |
| [`fulguris/view/webrtc/WebRtcPermissionsModelTest.kt`](app/src/test/java/fulguris/view/webrtc/WebRtcPermissionsModelTest.kt) | 225 | Tests WebRtcPermissionsModel.requestPermission: grant/deny of resources and permissions decides PermissionRequest.grant vs deny, incl. pre-granted. |
| [`jp/hazuki/yuzubrowser/adblock/filter/unified/ContainsFilterTest.kt`](app/src/test/java/jp/hazuki/yuzubrowser/adblock/filter/unified/ContainsFilterTest.kt) | 34 | Tests vendored ContainsFilter.check matches a substring pattern (/lite2/ads.js) against a mocked Uri's string form. |
| [`jp/hazuki/yuzubrowser/adblock/filter/unified/MokitoExtensions.kt`](app/src/test/java/jp/hazuki/yuzubrowser/adblock/filter/unified/MokitoExtensions.kt) | 21 | Test-only helper defining whenever(...) as a thin wrapper over Mockito.`when`, used by the vendored filter tests. |
| [`jp/hazuki/yuzubrowser/adblock/filter/unified/PatternMatchFilterTest.kt`](app/src/test/java/jp/hazuki/yuzubrowser/adblock/filter/unified/PatternMatchFilterTest.kt) | 95 | Single check() test covering ABP pattern syntax in PatternMatchFilter: wildcards, \| start, \| end, \|\| domain, ^ separators, real patterns. |
| [`jp/hazuki/yuzubrowser/adblock/filter/unified/StartEndFilterTest.kt`](app/src/test/java/jp/hazuki/yuzubrowser/adblock/filter/unified/StartEndFilterTest.kt) | 39 | Tests vendored StartEndFilter.check against mocked Uri schemeSpecificPart values for a bare-domain filter. |
| [`jp/hazuki/yuzubrowser/adblock/filter/unified/StartsWithFilterTest.kt`](app/src/test/java/jp/hazuki/yuzubrowser/adblock/filter/unified/StartsWithFilterTest.kt) | 44 | Tests vendored StartsWithFilter.check: matching path prefix matches, non-prefix host does not, using mocked Uri schemeSpecificPart. |

---

## 9. Where do I change…?

Quick routing table for common tasks.

| Task | Start here |
|---|---|
| Toolbar / address bar / tab strip UI | `apex/browser/browser/ + view/AddressBarLayout.kt` |
| Keyboard, D-pad or remote input handling | `activity/WebBrowserActivity.kt (dispatchKeyEvent) + docs/features/remote.md` |
| Android TV mouse cursor | `cursor/CursorController.kt + docs/features/gamepad.md` |
| A new setting | `settings/preferences/UserPreferences.kt + res/xml/preference_*.xml + settings/fragment/` |
| Page loading / SSL / blocking per page | `view/WebPageClient.kt` |
| Progress, fullscreen, JS dialogs, file chooser | `view/WebPageChromeClient.kt` |
| Tab create/close/restore/reorder | `browser/TabsManager.kt + view/TabInitializer.kt` |
| History / bookmarks / downloads storage | `database/ + browser/bookmarks + download/` |
| Ad-block rules and lists | `adblock/ + jp/hazuki/yuzubrowser/adblock/` |
| Search engines and suggestions | `search/ (engine/ for definitions, suggestions/ for providers)` |
| Injected JS / built-in pages | `src/main/js, src/main/html (compiled by Mezzanine) + html/` |
| Dependency wiring | `di/AppModule.kt, di/AppBindsModule.kt` |
| Themes and colours | `res/values/styles*.xml, color/, AppTheme.kt, AccentTheme.kt` |
| Translations | `L10N.md — strings come from subs/l10n, not hand-edited XML` |
| Build variants / application ids | `app/build.gradle (flavour dimensions) + docs/features/agent-variant.md` |
| On-device testing | `scripts/tests/ (see AGENTS.md)` |

---

## Regenerating this index

The file lists, declaration names, line counts, the manifest/resource inventory and
the settings-screen tree are extracted mechanically from the tree (so they cannot
drift silently); the purpose lines are written from the code.

The extraction pipeline lives in `.temp/` and is four scripts:

| Script | Produces |
|---|---|
| `code_index.py` | `.temp/index.json` — files, packages, declarations, manifest, resources |
| `make_units.py` | `.temp/units/*.json` — balanced work units for the purpose lines |
| `settings_tree.py` | `.temp/settings_table.md` — the settings navigation tree |
| `render_index.py` | this file |

`.temp/` is gitignored, so copy the scripts somewhere durable if you want to keep the
pipeline runnable after a clean checkout.

*Source revision at generation time: `8a90ecb` on `master` (working tree was not clean).*
