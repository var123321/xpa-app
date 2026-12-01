# Decomposing `WebBrowserActivity`

`app/src/main/java/apex/browser/activity/WebBrowserActivity.kt` is ~7,100 lines and
does nearly everything: window setup, insets, tool bar binding, tab lifecycle,
menus, downloads, cursor wiring, gestures, dialogs, url-bar state. It is the
single biggest maintenance risk in the codebase — every feature touches it, and
a new contributor cannot hold it in their head.

This document tracks the incremental extraction. The rule for every step is the
same: **behaviour must not change**, the activity keeps a thin forwarding method
so call sites and tests stay valid, and the extracted class takes its
dependencies as lambdas/interfaces rather than a `WebBrowserActivity` reference
so it stays testable and does not create a leak.

## Done

| Extracted | New home | Notes |
|---|---|---|
| Window insets / cutout handling | `activity/WebBrowserActivityInsets.kt` | Extension function on the activity; no state of its own. |
| Download progress pill + notification | `download/DownloadProgressController.kt` | Owns the `DownloadManager` poller, the ticker `Runnable` and the ongoing notification. The activity only forwards `showDownloadProgressForId` / `hideDownloadProgressForId` and calls `release()` in `onDestroy`. |

## Next candidates (in rough order of value / risk)

1. **Menu construction and `executeAction`.** The `onCreateOptionsMenu` /
   `executeAction` pair is the biggest switch in the file. A
   `MenuController(activity, actions: BrowserActions)` can build the menu from a
   list of descriptors and dispatch by id, leaving the activity with the actions
   that genuinely need its state.
2. **Tab lifecycle bookkeeping** (`notifyTabViewAdded`, `notifyTabViewRemoved`,
   `closeCurrentTabIfEmpty`, tab counters and the tab-bar visibility rules).
3. **URL bar focus/edit model** — the `label vs url`, `enterEdit`, back-to-label
   state machine. This is the most tested area (see `scripts/tests/url_field_tests.py`),
   which makes it a safe refactor: the tests catch a regression immediately.
4. **Context-menu / long-press dialogs** (`showLongPressLinkImageDialog` and
   friends) into `ui/dialog/`.
5. **Gesture wiring** (`EdgeSwipe`, pull-to-refresh, fling) into the composed UI
   layer.

## Leak detection

`app/build.gradle` enables **LeakCanary** in `debugImplementation`. It watches
every destroyed activity and reports a retained `WebBrowserActivity` (plus the
reference chain) in logcat and a notification.

How to use it while working on this file:

1. Install the agent debug build: `python scripts/tools/install.py --build --all`.
2. Browse a few pages, open the tool bar, the tabs panel and a download, then
   rotate the device and press back out of the activity.
3. Check logcat for `LeakCanary` — a leak report names the field that retains
   the activity.

Typical leaks in this class are: a `Handler` callback posted without a token, a
listener registered on a long-lived object (`DownloadManager`, `InputManager`,
`ViewTreeObserver`) and never removed, or a static/singleton holding a view.

## Adding the next extraction

1. Write the new class with lambdas for its host dependencies.
2. Move the fields and the private methods; leave public methods as one-line
   forwards.
3. `release()` anything with a `Handler` or a listener from `onDestroy`.
4. Build, install, and run the relevant test group
   (`python scripts/tests/run.py --all --group smoke` at minimum, plus the group
   that covers the area you touched).
