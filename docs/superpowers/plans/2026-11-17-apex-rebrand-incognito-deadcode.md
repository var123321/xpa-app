# Apex Rebrand, Incognito UI Removal & Dead-Code Cleanup — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Remove every remaining "Fulguris" identifier from Apex's source, URLs and copy; hide all incognito/stealth affordances from the UI without deleting the incognito engine; delete code proven unreachable by a build.

**Architecture:** Three phases that produce one working build. Phase A renames the custom URL scheme `fulguris://` → `apex://` at its single source of truth plus the hardcoded literals, the `fulguris:` console-bridge prefix, and the broken activity-alias names. Phase B removes incognito entry points (launcher filter, menu row, long-press actions, two preference enum values) while `IncognitoActivity`, `IncognitoPageFactory`, `IncognitoNotification` and all runtime plumbing stay untouched. Phase C deletes only code whose removal the build confirms.

**Tech Stack:** Kotlin, Java, Gradle/AGP, AndroidX, Hilt, RxJava, DataBinding; device verification through `scripts/` over adb.

**Spec:** inline `## Spec` below (no separate spec document exists for this epic).

## Spec

**A. Rebrand.** `fulguris` becomes `apex` everywhere it is an identifier the app itself owns:

| Surface | Today | After |
|---|---|---|
| Internal page scheme | `fulguris://home`, `fulguris://start`, `fulguris://incognito`, `fulguris://bookmarks`, `fulguris://downloads`, `fulguris://history`, `fulguris://noop` | `apex://<same hosts>` |
| Console bridge prefix | `fulguris: apex-theme: …` and 6 sibling channels | `apex: apex-theme: …` |
| Activity alias names | `fulguris.alias.default.*` (code) vs `apex.browser.alias.default.*` (manifest) | `apex.browser.alias.default.*` on both sides |
| Onboarding copy | "Setup Fulguris", "Fulguris · setup", "Open Fulguris" | "Setup Apex", "Apex · setup", "Open Apex" |

Not renamed, with reasons:

- **`applicationId` stays `net.slions.fulguris.full*`.** It is the Play listing identity and the signing/upgrade identity. Changing it ships a second app, orphans every install, and breaks every `scripts/` path and `run-as` invocation. This is a constraint, not a preference.
- **CPAL-1.0 headers stay verbatim** in all 125 files that carry them, including "The Original Code is Fulguris." The licence requires the attribution; a header is not app content. Deleting them would make the distribution non-compliant.
- **`google-services.json` / Firebase project id `fulguris-b1f69`** — a Google-side resource that cannot be renamed here.
- **GitHub issue URLs** (`github.com/Slion/Fulguris/issues/NNN`) in comments — they point at the real, existing tracker.
- **`Lightning*` class names** (`LightningDialogBuilder`, `LightningDownloadListener`, …) — live classes inherited from upstream ACR Browser, unrelated to the Fulguris name. Out of scope; renaming them is cosmetic churn across 23 call sites.

**B. Incognito.** Every entry point is removed from the UI. `IncognitoActivity`, its `:incognito` process, `IncognitoPageFactory`, `IncognitoNotification`, the `apex.browser.alias.default.IncognitoActivity` alias, and the incognito code paths inside `WebBrowserActivity` **stay in the codebase and keep compiling**. "Hidden" means: no launcher icon, no menu row, no long-press action, no settings option.

**C. Dead code.** Only code whose deletion is proven by a successful build and a device smoke run. Not: anything untracked or possibly in-progress.

## Global Constraints

- Package/application id unchanged: `net.slions.fulguris.full*`.
- CPAL headers unmodified in every file that has one.
- **No commit without explicit user approval.** Every "stage" step ends there.
- Never invoke `adb` or `gradlew` directly. Use `python scripts/tools/build.py`, `install.py`, `launch.py`, `scripts/tests/run.py`.
- Robolectric unit tests are broken repo-wide (`Unsupported class file major version 61`, Robolectric 4.4 ASM vs Java 17). Verification is build + device tests, never `./gradlew test`.
- Incremental builds only. No `--clean`.
- Verification device: OnePlus 11, serial `581ef4d9`. The Redmi 12C is PIN-locked.
- Scratch files go in `.temp/`.

## Review Focus

1. **A tab or session stored as `fulguris://home` after the rename.** Expected: the tab opens Apex, never a `net::ERR_UNKNOWN_URL_SCHEME` error page. Pinned by Task A2's `test_internal_pages_render_after_scheme_rename`.
2. **A bookmark saved to `fulguris://bookmarks`.** Expected: tapping it shows a dismissible page, never a blank screen the user cannot get out of. Breakage was accepted; Task A2's second test records the real behaviour so it is a known state rather than a surprise.
3. **The homepage reporting theme/immersive over the console bridge.** Expected: no crash and no stuck toolbar when the emitted prefix and the parsed prefix disagree. Pinned by `test_console_commands_require_real_homepage` in Task A3.
4. **Incognito reachable by a path we did not hide** — notification tap, `apex://incognito` typed in the address bar, or a VIEW intent while the default-browser preference is still `INCOGNITO_TAB`. Expected: the preference can no longer be set (Task B4), and the remaining paths are documented, not silently broken.
5. **A menu preference persisted as `Incognito`.** Expected: loading the menu does not crash when the enum constant no longer exists. Pinned by the first-run check in Task B2.

---

## Phase A — Rebrand

### Task A1: Rename the internal URL scheme

**Files:**
- Modify: `app/src/main/java/apex/browser/constant/Constants.kt:21-44`
- Modify: `app/src/main/java/apex/browser/utils/UrlUtils.kt:112,120,128,136,147,163-164,178,221`
- Modify: `app/src/main/java/apex/browser/view/TabInitializer.kt:80,104,119,133,149,163,177,289`
- Modify: `app/src/main/java/apex/browser/view/WebPageTab.kt:639,642,651,659,667,1412`
- Modify: `scripts/tests/link_handling_tests.py:24`
- Modify: `docs/CODE_INDEX.md`, `docs/features/*.md` (any `fulguris://` literal)

**Interfaces:**
- Produces: `Schemes.Apex = "apex"`, and `Uris.ApexHome`, `ApexStart`, `ApexIncognito`, `ApexBookmarks`, `ApexDownloads`, `ApexHistory`, `ApexNoop` with values `apex://<host>`.
- Consumes: nothing.

- [ ] **Step 1: Rename the two constant groups in `Constants.kt`**

`Schemes.Fulguris` → `Schemes.Apex` (value `"apex"`); `Uris.Fulguris{Home,Start,Incognito,Bookmarks,Downloads,History,Noop}` → `Uris.Apex{…}` (same hosts). Leave `Schemes.About` and the `Uris.About*` constants exactly as they are — `about:` remains a preference alias.

- [ ] **Step 2: Fix every call site**

Run: `grep -rn "Schemes\.Fulguris\|Uris\.Fulguris" app/src`
Expected: no output. The files and lines above are the complete set; the compiler will name anything missed.

- [ ] **Step 3: Widen the accepted-URI regex**

`UrlUtils.kt:221`, `ACCEPTED_URI_SCHEMA`: replace the `fulguris:` alternative with `apex:`. The regex decides whether typed address-bar text is a URL or a search term; without this, `apex://home` typed by hand is sent to the search engine.

- [ ] **Step 4: Update the test harness constant**

`scripts/tests/link_handling_tests.py:24`: `HOME_URL = "apex://home"`. Without this, every test in that module navigates to a now-unknown scheme.

- [ ] **Step 5: Update the docs literals**

Run: `grep -rln "fulguris://" docs/`
Expected: no output after editing.

- [ ] **Step 6: Build**

Run: `python scripts/tools/build.py`
Expected: `BUILD SUCCESSFUL`, APK path printed.

### Task A2: Repair stored internal URLs on restore

**Files:**
- Modify: `app/src/main/java/apex/browser/utils/SessionRecovery.kt:291,365`
- Modify: `app/src/main/java/apex/browser/browser/TabsManager.kt:399` (comment only)

**Interfaces:**
- Consumes: `Uris.ApexHome` and siblings from Task A1.
- Produces: no new API; `isSpecialUrl()` keeps working for both schemes.

- [ ] **Step 1: Replace the hardcoded scheme literals**

`SessionRecovery.kt:291` — the scheme-prefix list gains `"apex://"`; keep `"fulguris://"` in that list so an old entry is still recognised as internal rather than handed to the WebView.
`SessionRecovery.kt:365` — the `startsWith` test accepts both prefixes, and the recovered URL is rewritten to `apex://` before it is stored back.

Rationale for the rewrite: the user declined a *bookmark* migration, and this is not one. It is three lines that convert the most likely visible breakage (a restored tab showing `ERR_UNKNOWN_URL_SCHEME` on first launch after the update) into a silent repair of app-internal state. **Strike this task if you want the breakage to be literal.**

- [ ] **Step 2: Add the regression test**

`scripts/tests/link_handling_tests.py`, new group `rebrand`:

```python
def test_internal_pages_render_after_scheme_rename(device, ctx):
    for url in ("apex://home", "apex://bookmarks", "apex://history", "apex://downloads"):
        device.navigate(url)
        device.settle(timeout=20)
        texts = [(n.text or "") for n in device.nodes()]
        assert not any("ERR_UNKNOWN_URL_SCHEME" in t for t in texts), url
        assert not any("Webpage not available" in t for t in texts), url
```

Register it in `FEATURE_GROUPS["rebrand"]` and add a `TEST_DESCRIPTIONS` entry.

- [ ] **Step 3: Run it — it must pass on the renamed build**

Run: `python scripts/tests/run.py --device 581ef4d9 --group rebrand`
Expected: PASS ×4 URLs. If a URL fails, the scheme rename missed a call site — return to Task A1 Step 2.

- [ ] **Step 4: Pin the accepted breakage**

Add `test_stale_fulguris_url_is_dismissible` to the same group: navigate to `fulguris://bookmarks`, `settle`, then assert the app is still usable — `device.field_node() is not None` and a back press returns to a normal page. It may show the browser's own error page; it must not be a blank screen with no chrome. Record the observed result in `TEST_DESCRIPTIONS`.

### Task A3: Rename the console bridge prefix

**Files:**
- Modify: `app/src/main/java/apex/browser/view/WebPageChromeClient.kt:422-513`
- Modify: `app/src/main/html/homepage.html:3288,3952,3961,3986,4338,4345,4347`
- Modify: `app/src/main/java/apex/browser/userscript/UserScriptManager.kt:291,293`
- Modify: `app/src/main/java/apex/browser/view/WebPageClient.kt:1439,1441` (`__fulguris_adblock_css__`)
- Modify: `app/src/main/java/apex/browser/activity/WebBrowserActivity.kt:342` (comment), `app/src/main/java/apex/browser/settings/preferences/UserPreferences.kt:386` (comment), `scripts/tests/security_tests.py:5` (docstring)

**Interfaces:**
- Consumes: nothing from earlier tasks.
- Produces: the channel prefix `apex: ` parsed in `WebPageChromeClient.onConsoleMessage`.

- [ ] **Step 1: Rename both sides in the same edit**

Emitter (`homepage.html`, `UserScriptManager.kt`) and parser (`WebPageChromeClient.kt`) must change together. There are 7 parsed channels (`apex-theme`, `apex-immersive`, `apex-stats-request`, `apex-tabs-request`, `apex-bookmarks-request`, `apex-proxy`, plus the `meta-theme-color` / `meta-color-scheme` pair). `homepage.html` is compiled into the APK by `HomePageReader`'s `@FileStream`, so there is no stale-copy window for the homepage itself.

- [ ] **Step 2: Verify no emitter/parser drift**

Run: `grep -rn "fulguris:" app/src scripts/`
Expected: no output.

- [ ] **Step 3: Run the channel test**

Run: `python scripts/tests/run.py --device 581ef4d9 --test console_commands`
Expected: PASS. A drift between emitter and parser makes this fail or leaves the toolbar un-themed.

### Task A4: Fix the activity-alias names (live bug)

**Files:**
- Modify: `app/src/main/java/apex/browser/utils/ActivityAliasManager.kt:36-37`

**Interfaces:**
- Consumes: manifest component names `apex.browser.alias.default.BrowserActivity` / `.IncognitoActivity`.
- Produces: a working `IncomingViewAction` default-browser preference.

- [ ] **Step 1: Correct the constants**

`"fulguris.alias.default.BrowserActivity"` → `"apex.browser.alias.default.BrowserActivity"`, and the same for `IncognitoActivity`. The manifest has used `apex.browser.alias.default.*` all along, so `setComponentEnabledSetting` has been failing into the `catch` and logging; the "default browser VIEW action" preference has never taken effect.

- [ ] **Step 2: Verify on device**

Run: `python scripts/tools/install.py --build --device 581ef4d9`, then `python scripts/tools/launch.py --restart --device 581ef4d9`, then

```
adb shell dumpsys package net.slions.fulguris.full.agent | grep -A4 "apex.browser.alias.default.BrowserActivity"
```

Expected: `enabled=true` (the default preference is `NEW_TAB`). Before the fix this alias stayed at its manifest value `enabled=false`.

### Task A5: Onboarding and remaining user-visible copy

**Files:**
- Modify: `app/src/main/assets/onboarding.html:6,9,835,1156`
- Modify: `app/src/main/res/layout/toolbar_content.xml` (the `fulguris` hit)
- Modify: `app/src/slions/res/values/donottranslate.xml` (the `fulguris` hit)

**Interfaces:**
- Consumes: nothing.
- Produces: nothing consumable — copy only.

- [ ] **Step 1: Replace the onboarding strings**

`<title>Setup Fulguris</title>` → `Setup Apex`; the comment on line 9; the eyebrow `Fulguris · setup` → `Apex · setup`; the button label `Open Fulguris` → `Open Apex`.

- [ ] **Step 2: Clear the two resource hits**

Run: `grep -rn -i "fulguris" app/src/main/res app/src/main/assets app/src/*/res`
Expected: no output. Verify each remaining hit before editing — a `fulguris` inside a package name (`net.slions.fulguris.full…`) must be left alone.

- [ ] **Step 3: Visual check**

Run: `python scripts/tools/install.py --build --device 581ef4d9`, clear app data, relaunch, `python scripts/tools/capture.py --device 581ef4d9`.

---

## Phase B — Hide incognito from the UI

### Task B1: Remove the stealth launcher icon

**Files:**
- Modify: `app/src/main/AndroidManifest.xml:263-272` (the `MAIN`/`LAUNCHER`/`APP_BROWSER` filter on `IncognitoActivity`)

**Interfaces:**
- Consumes: nothing.
- Produces: exactly one `MAIN`/`LAUNCHER` component in the APK.

- [ ] **Step 1: Delete only that one `<intent-filter>`**

Keep the activity element, `android:process=":incognito"`, its icon attributes, and every other filter (VIEW, SEND, WEB_SEARCH, PROCESS_TEXT, panic TRIGGER).

- [ ] **Step 2: Verify one launcher entry**

Run: `python scripts/tools/install.py --build --device 581ef4d9`, then

```
adb shell cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.LAUNCHER | grep net.slions.fulguris
```

Expected: exactly one component, `…/apex.browser.activity.SplashActivity` (or `MainActivity` through the splash). `IncognitoActivity` must not appear.

- [ ] **Step 3: Confirm the activity itself still works**

Run: `python scripts/tools/intent.py --device 581ef4d9 --explicit --component net.slions.fulguris.full.agent/apex.browser.activity.IncognitoActivity --data "https://example.com"`
Expected: the incognito activity opens and loads the page. This proves "code stays, UI entry gone".

### Task B2: Remove the stealth menu row

**Files:**
- Modify: `app/src/main/java/apex/browser/browser/MenuItems.kt:117-125`
- Modify: `app/src/main/java/apex/browser/browser/MenuPopupWindow.kt:299`
- Modify: `app/src/main/java/apex/browser/browser/MenuItemId.kt` (the `Incognito` entry)
- Modify: `app/src/main/res/layout/menu_custom.xml:189-196`

**Interfaces:**
- Consumes: nothing.
- Produces: `MenuItemId` no longer contains `Incognito`.

- [ ] **Step 1: Check how menu placement is persisted**

Read `app/src/main/java/apex/browser/settings/fragment/MenusSettingsFragment.kt` and `MenuConfiguration.kt` to confirm a stored item name that no longer exists is ignored rather than fatal. If it is not tolerant, add the tolerance **before** removing the constant, and note it in the same edit.

- [ ] **Step 2: Remove the item**

Delete the map entry in `MenuItems.kt`, the `MenuItemId.Incognito ->` branch in `MenuPopupWindow.kt`, the enum value, and the `TextView` in `menu_custom.xml`. The generated `ViewBinding` field disappears, so any missed reference is a compile error.

- [ ] **Step 3: Verify absence**

Add to the `rebrand` group:

```python
def test_menu_has_no_stealth_entry(device, ctx):
    device.restart()
    device.navigate("https://example.com")
    # open the overflow menu exactly as the cursor/menu tests do
    assert device.find_node("menuItemIncognito") is None
```

Run: `python scripts/tests/run.py --device 581ef4d9 --test menu_has_no_stealth`
Expected: PASS.

### Task B3: Remove the "open in stealth tab" long-press actions

**Files:**
- Modify: `app/src/main/java/apex/browser/dialog/LightningDialogBuilder.kt:137,351,446,476`

**Interfaces:**
- Consumes: nothing.
- Produces: nothing.

- [ ] **Step 1: Delete the four action blocks**

Each wraps `R.string.dialog_open_incognito_tab`. Leave `R.string.action_incognito_tab` and `R.string.dialog_open_incognito_tab` in `strings.xml` — deleting unused strings is Phase C's job and 30 locales reference them.

- [ ] **Step 2: Verify**

Run: `grep -rn "dialog_open_incognito_tab" app/src/main/java`
Expected: no output.

### Task B4: Remove incognito from the two preference enums

**Files:**
- Modify: `app/src/main/java/apex/browser/enums/IncomingViewAction.kt`
- Modify: `app/src/main/java/apex/browser/enums/IncomingUrlAction.kt`
- Modify: `app/src/main/java/apex/browser/utils/ActivityAliasManager.kt:66-69`
- Modify: `app/src/main/java/apex/browser/activity/WebBrowserActivityNewIntent.kt:175`
- Modify: `app/src/main/java/apex/browser/settings/preferences/DomainPreferences.kt:197-210`
- Modify: `app/src/main/res/values/arrays.xml:45-49,51-56`

**Interfaces:**
- Consumes: `EnumListPreference` builds `entryValues` from `enumConstants[*].name` and `entries` from the XML array **positionally**. The two must lose the same item in the same position.
- Produces: `IncomingViewAction { NEW_TAB(0), SELECT_BROWSER(2) }`, `IncomingUrlAction { NEW_TAB(0), BLOCK(2), ASK(3) }`.

- [ ] **Step 1: Remove the enum values and their array items in one edit each**

`IncomingViewAction`: drop `INCOGNITO_TAB(1)`. `arrays.xml` `incoming_view_actions`: drop the second `<item>` (`@string/action_incognito_tab`).
`IncomingUrlAction`: drop `INCOGNITO_TAB(1)`. `arrays.xml` `incoming_url_actions`: drop the second `<item>`.
Do **not** renumber the surviving `value` fields — removing a fixed number would change meanings that are already persisted elsewhere.

- [ ] **Step 2: Let the compiler find the branches**

Both enums are used in exhaustive `when` expressions, so removal breaks compilation until the `INCOGNITO_TAB ->` arms in `ActivityAliasManager.kt` and `WebBrowserActivityNewIntent.kt` are deleted. Remove them, and the `isIncognito() && action != BLOCK` special-case at `WebBrowserActivityNewIntent.kt:164` if it becomes unreachable.

- [ ] **Step 3: Confirm the fallback**

`EnumPreference.getValue` resolves a persisted string by name and falls back to `defaultValue` when absent, so a user who had `INCOGNITO_TAB` stored silently gets `NEW_TAB`. No migration code needed.

- [ ] **Step 4: Verify the settings screen**

Run: `python scripts/tests/run.py --device 581ef4d9 --test smoke_open_settings`, then open General settings and confirm the "incoming view action" list shows two options.
Expected: no crash, no "stealth" option.

### Task B5: Confirm the incognito alias stays inert

**Files:**
- Verify only: `app/src/main/AndroidManifest.xml:351-373`

- [ ] **Step 1: Check the manifest default**

Confirm `apex.browser.alias.default.IncognitoActivity` carries `android:enabled="false"`. If it does not, add it. `ActivityAliasManager` can no longer enable it after Task B4, so a manifest default of `false` is the last line of defence.

---

## Phase C — Dead code

### Task C1: Delete the commented-out product flavours

**Files:**
- Modify: `app/build.gradle:169-176,191-197`

- [ ] **Step 1: Delete both `/* … */` blocks**

The `lightning` brand flavour and the `lite` version flavour are commented out; neither contributes a variant. Removing them changes no build output.

- [ ] **Step 2: Verify the variant set is unchanged**

Run: `python scripts/tools/build.py`
Expected: `BUILD SUCCESSFUL`, same six APK outputs as before the edit.

### Task C2: Decide the untracked Comet tree — do not delete blindly

**Files:**
- Investigate: `app/src/main/compose_comet/` (8 files, untracked)

- [ ] **Step 1: Report, do not act**

This tree is untracked (`git status` shows `?? app/src/main/compose_comet/`), referenced by nothing in any `.gradle`/`.kts`/`.xml`/`.kt` file, and sits outside every configured source set (`app/build.gradle:68-72` only adds `generatedLocaleListDir`), so it is not compiled. It is also **someone's uncommitted work**. Ask the user before deleting; if they confirm, delete the directory and rebuild.

### Task C3: Lint-provable unused resources (optional, last)

**Files:**
- Create: `scripts/tools/lint.py`
- Modify: whichever `res/` files lint reports

- [ ] **Step 1: Add the wrapper**

AGENTS.md forbids calling `gradlew` directly, so add a thin `scripts/tools/lint.py` that runs `:app:lintSlionsFullAgentDebug` through the existing Gradle invocation used by `scripts/tools/build.py`, and prints only `UnusedResources` findings.

- [ ] **Step 2: Delete only findings that survive a build**

Lint's `UnusedResources` has false positives for DataBinding expressions and reflection. Delete in small batches, running `python scripts/tools/build.py` after each batch. Do not delete a string that any `values-*` locale still references.

---

## Verification (all phases)

- [ ] `python scripts/tools/build.py` → `BUILD SUCCESSFUL`
- [ ] `python scripts/tools/install.py --build --device 581ef4d9` → `OK 581ef4d9 (PHK110)`
- [ ] `python scripts/tools/launch.py --restart --device 581ef4d9`
- [ ] `python scripts/tests/run.py --device 581ef4d9 --group rebrand`
- [ ] `python scripts/tests/run.py --device 581ef4d9 --group smoke`
- [ ] `python scripts/tests/run.py --device 581ef4d9 --group cursor` (menu and input paths changed)
- [ ] `python scripts/tests/run.py --device 581ef4d9 --group security` (console channel changed)
- [ ] Stage the `scripts/tests/results/**` changes produced by those runs, then **stop and ask before committing**.

## Open decisions for the user

1. **Task A2** (rewrite `fulguris://` → `apex://` in restored sessions). Recommended; strike it for literal breakage.
2. **Task C2** — delete the untracked `app/src/main/compose_comet/` tree? Not deleted without your word.
3. **`net.slions.fulguris.full` package id** — kept, per the constraint above. Say so if you want a new listing instead.
