"""Shared helpers to drive the app over adb and build / install it.

Pure standard library so it runs anywhere Python 3 is available. Both the tools in this folder
and the tests in ../tests import from here so we never call adb directly from the shell.
"""
from __future__ import annotations

import glob
import os
import re
import shutil
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from collections.abc import Callable
from dataclasses import dataclass

# Default package / launcher activity for the slionsFullAgentDebug variant.
# "agent" is a PUBLISHER-dimension flavor (like download/fdroid) that carries a
# robot launcher icon and a ".agent" application-id suffix, dedicated to
# automated testing so agent-driven builds never clobber a developer's own
# debug/release install. The test harness builds slionsFullAgentDebug
# (debuggable, so it supports run-as / logcat). See docs/features/agent-variant.md.
DEFAULT_PACKAGE = "com.apex.browser.full.agent.debug"
LAUNCH_ACTIVITY = "apex.browser.activity.SplashActivity"
MAIN_ACTIVITY = "apex.browser.activity.MainActivity"

# Gradle assemble task / APK location per Agent variant. agentDebug is the
# default (debuggable, so it supports run-as / logcat) and what the test harness
# uses; agentRelease is a minified/shrunk build for testing release behavior.
AGENT_VARIANTS = {
    "agentDebug": (":app:assembleSlionsFullAgentDebug",
                   "app/build/outputs/apk/slionsFullAgent/debug/*.apk"),
    "agentRelease": (":app:assembleSlionsFullAgentRelease",
                     "app/build/outputs/apk/slionsFullAgent/release/*.apk"),
}
DEFAULT_BUILD_TYPE = "agentDebug"

# Key codes we use.
KEY_BACK = 4
KEY_HOME = 3
KEY_DPAD_UP = 19
KEY_DPAD_DOWN = 20
KEY_DPAD_LEFT = 21
KEY_DPAD_RIGHT = 22
KEY_DPAD_CENTER = 23
KEY_ENTER = 66
KEY_SEARCH = 84
KEY_BUTTON_A = 96
KEY_MEDIA_FAST_FORWARD = 90
KEY_MEDIA_PLAY_PAUSE = 85
KEY_MEDIA_REWIND = 89


def repo_root() -> str:
    return os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))


# --- Build / install -------------------------------------------------------


def gradle_build(build_type: str = DEFAULT_BUILD_TYPE, clean: bool = False,
                 rerun: bool = False) -> int:
    """Run the Agent assemble task for the given build type. Returns the exit code.

    ``rerun`` re-executes every task without deleting build/ first: the repair for a
    Gradle incremental state that lost an output (e.g. a generated class missing from the
    APK -> NoClassDefFoundError at runtime) when a clean rebuild is not wanted.
    """
    gradle_task, _ = AGENT_VARIANTS[build_type]
    root = repo_root()
    gradlew = os.path.join(root, "gradlew.bat" if os.name == "nt" else "gradlew")
    tasks = ["clean", gradle_task] if clean else [gradle_task]
    if rerun:
        tasks.append("--rerun-tasks")
    print(f"Building {' '.join(tasks)} ...")
    result = subprocess.run([gradlew] + tasks, cwd=root)
    return result.returncode


def apk_path(build_type: str = DEFAULT_BUILD_TYPE) -> str | None:
    _, apk_glob = AGENT_VARIANTS[build_type]
    matches = glob.glob(os.path.join(repo_root(), apk_glob))
    if not matches:
        return None
    return max(matches, key=os.path.getmtime)


# Gradle unit-test task per Agent variant (the JVM/Robolectric suite in app/src/test).
AGENT_UNIT_TEST_TASKS = {
    "agentDebug": ":app:testSlionsFullAgentDebugUnitTest",
    "agentRelease": ":app:testSlionsFullAgentReleaseUnitTest",
}


def gradle_unit_test(build_type: str = DEFAULT_BUILD_TYPE, tests: list[str] | None = None) -> int:
    """Run the JVM unit-test suite for the given build type. Returns the exit code.

    ``tests`` optionally restricts the run to classes/methods Gradle's ``--tests``
    filter matches (e.g. ``app/src/test/.../FooTest.kt`` -> ``*FooTest``).
    """
    root = repo_root()
    gradlew = os.path.join(root, "gradlew.bat" if os.name == "nt" else "gradlew")
    task = AGENT_UNIT_TEST_TASKS[build_type]
    cmd = [gradlew, task]
    for t in tests or []:
        cmd += ["--tests", t]
    print("Running " + " ".join(cmd[1:]) + " ...")
    return subprocess.run(cmd, cwd=root).returncode


def install_apk(serial: str, apk: str) -> bool:
    result = subprocess.run(
        [_get_adb_bin(), "-s", serial, "install", "-r", "-t", apk],
        capture_output=True,
        encoding="utf-8",
        errors="replace",
    )
    return "Success" in (result.stdout or "")


def connect(host: str) -> bool:
    """Connect to a wireless-debugging endpoint (host like 192.168.0.215:43299)."""
    result = subprocess.run(
        [_get_adb_bin(), "connect", host],
        capture_output=True,
        encoding="utf-8",
        errors="replace",
        timeout=20,
    )
    return "connected" in (result.stdout or "").lower()


# --- adb plumbing ----------------------------------------------------------


def _get_adb_bin() -> str:
    bin_path = shutil.which("adb")
    if bin_path:
        return bin_path
    sdk_adb = os.path.expanduser(r"~\AppData\Local\Android\Sdk\platform-tools\adb.exe")
    if os.path.isfile(sdk_adb):
        return sdk_adb
    return "adb"


def _adb(serial: str | None, args: list[str], timeout: int = 30) -> str:
    """Run an adb command, retrying a few times on timeout / transient failure.

    Network adb devices (e.g. an Android TV over Wi-Fi) can be slow enough for
    commands like `uiautomator dump` to intermittently time out, so we retry
    before giving up rather than letting one slow round trip fail a test.
    """
    cmd = [_get_adb_bin()]
    if serial:
        cmd += ["-s", serial]
    cmd += args
    last_error: Exception | None = None
    for _ in range(3):
        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                encoding="utf-8",
                errors="replace",
                timeout=timeout,
            )
            out = result.stdout or ""
            if args != ["devices"] and ("offline" in out or "error: device" in out or "no devices" in out):
                # Connection dropped; retry so the device has a moment to come back.
                time.sleep(1.0)
                continue
            return out
        except subprocess.TimeoutExpired as e:
            last_error = e
            time.sleep(1.0)
    if last_error:
        raise last_error
    return ""


def list_devices() -> list[str]:
    out = _adb(None, ["devices"])
    devices = []
    for line in out.splitlines()[1:]:
        line = line.strip()
        if line and "\tdevice" in line:
            devices.append(line.split("\t", 1)[0])
    return devices


def resolve_devices(device: str | None, use_all: bool) -> list[str]:
    """Resolve which devices to act on, exiting with a message when ambiguous."""
    connected = list_devices()
    if not connected:
        print("No devices connected over adb.")
        sys.exit(2)
    if device:
        if device not in connected:
            print(f"Device {device} not found. Connected: {', '.join(connected)}")
            sys.exit(2)
        return [device]
    if use_all or len(connected) == 1:
        return connected
    print("Multiple devices connected; pass --device SERIAL or --all:")
    for d in connected:
        print(f"  {device_label(d)}")
    sys.exit(2)


def detect_package(serial: str) -> str:
    out = _adb(serial, ["shell", "pm", "list", "packages", "fulguris"])
    packages = [l.replace("package:", "").strip() for l in out.splitlines() if l.strip()]
    if not packages:
        return DEFAULT_PACKAGE
    if DEFAULT_PACKAGE in packages:
        return DEFAULT_PACKAGE
    # Prefer an Agent build, then fall back to a plain debug build, then anything.
    agent = [p for p in packages if ".agent." in p]
    if agent:
        return agent[0]
    debug = [p for p in packages if p.endswith(".debug")]
    return debug[0] if debug else packages[0]


def force_stop(serial: str, package: str) -> None:
    _adb(serial, ["shell", "am", "force-stop", package])


_leanback_cache: dict[str, bool] = {}


def is_leanback(serial: str) -> bool:
    """True if the device advertises the Android TV (leanback) system feature."""
    if serial not in _leanback_cache:
        out = _adb(serial, ["shell", "pm", "list", "features"])
        _leanback_cache[serial] = "android.software.leanback" in out
    return _leanback_cache[serial]


def screen_size(serial: str) -> tuple[int, int]:
    """Logical (app) screen size in pixels, parsed from `wm size`.

    `input tap` / `keyevent` use LOGICAL coordinates, which is the *override* size when one is
    set (e.g. a 4K panel driven at 1080p: `Physical size: 3840x2160` / `Override size: 1920x1080`)
    and the *physical* size otherwise. The physical line is printed first, so taking the first
    ``NxN`` would tap the wrong place on such a device (a "center" tap lands off-page). Prefer an
    override when present, then the physical size, then any size. Falls back to a sane default.
    """
    out = _adb(serial, ["shell", "wm", "size"])
    m = re.search(r"Override size:\s*(\d+)x(\d+)", out)
    if not m:
        m = re.search(r"Physical size:\s*(\d+)x(\d+)", out)
    if not m:
        m = re.search(r"(\d+)x(\d+)", out)
    return (int(m.group(1)), int(m.group(2))) if m else (1920, 1080)


def foreground_package(serial: str) -> str | None:
    """Package of the top resumed (foreground) activity, if any.

    Handles dumpsys formats across Android versions (Android 11 to 16+):
    ``topResumedActivity=``, ``mResumedActivity:``, ``ResumedActivity:``, ``Resumed:``.
    """
    out = _adb(serial, ["shell", "dumpsys", "activity", "activities"])
    m = re.search(r"(?:topResumedActivity|mResumedActivity|ResumedActivity|Resumed)[=:].*?([\w.]+)/", out)
    return m.group(1) if m else None


def wait_until(predicate: Callable[[], bool], timeout: float = 10.0, interval: float = 0.3) -> bool:
    """Poll a predicate until it is true or the timeout elapses."""
    deadline = time.time() + timeout
    while time.time() < deadline:
        if predicate():
            return True
        time.sleep(interval)
    return predicate()


def _start_app(serial: str, package: str) -> None:
    _adb(serial, ["shell", "am", "start", "-n", f"{package}/{LAUNCH_ACTIVITY}"])
    time.sleep(2.0)


def start_action(serial: str, package: str, action: str, wait: float = 2.0) -> None:
    """Start the main activity with a custom intent action (e.g. ``fulguris.action.OPEN_CONFIGURATION``).

    The app must already be running (see :func:`launch` / :func:`settle`); the main
    activity is ``singleTask`` so this goes through its ``onNewIntent``.
    """
    _adb(serial, ["shell", "am", "start", "-n", f"{package}/{MAIN_ACTIVITY}", "-a", action])
    time.sleep(wait)


def start_data(serial: str, package: str, data: str, action: str = "android.intent.action.VIEW",
               explicit: bool = False, wait: float = 2.5) -> str:
    """Deliver an intent carrying a data URI to the app.

    By default the intent is **implicit** (``-p package``) so it goes through the
    manifest's intent filters — that is what proves a filter actually claims the
    scheme. Pass ``explicit=True`` to target the main activity with ``-n`` instead,
    which bypasses filter matching.

    Returns the ``am start`` output so a failed resolution is visible rather than
    silently ignored.
    """
    cmd = ["shell", "am", "start", "-a", action]
    if explicit:
        cmd += ["-n", f"{package}/{MAIN_ACTIVITY}"]
    else:
        cmd += ["-p", package]
    cmd += ["-d", data]
    output = _adb(serial, cmd)
    time.sleep(wait)
    return output


def deliver_intent(serial: str, package: str, action: str, data: str | None = None,
                   wait: float = 2.5, component: str | None = None) -> str:
    """Deliver an intent **implicitly**, the way another installed app would.

    Uses ``-p package`` (never ``-n``) so the system resolves it through the
    manifest's intent filters: that is what proves a filter really claims the action
    or URI scheme, and that reaching the handler needs no user interaction.
    ``data`` is optional because PanicKit's trigger action carries none.

    ``component`` switches to an explicit ``-n package/activity`` delivery. Use it when
    the scheme resolves to more than one activity (Fulguris claims ``apex`` on
    MainActivity, its BrowserActivity alias and IncognitoActivity, so an implicit VIEW
    opens the system chooser first): a sender that means a specific handler names the
    component instead, and ``exported`` is enforced for every caller exactly the same.

    Returns the ``am start`` output so a failed resolution is visible rather than
    silently ignored.
    """
    cmd = ["shell", "am", "start", "-a", action]
    cmd += ["-n", component] if component else ["-p", package]
    if data is not None:
        cmd += ["-d", data]
    output = _adb(serial, cmd)
    time.sleep(wait)
    return output


def start_share_text(serial: str, package: str, text: str, explicit: bool = False,
                     wait: float = 2.5) -> str:
    """Deliver an ``ACTION_SEND`` / ``text/plain`` intent (the share sheet receiving side)."""
    cmd = ["shell", "am", "start", "-a", "android.intent.action.SEND"]
    if explicit:
        cmd += ["-n", f"{package}/{MAIN_ACTIVITY}"]
    else:
        cmd += ["-p", package]
    cmd += ["-t", "text/plain", "-e", "android.intent.extra.TEXT", text]
    output = _adb(serial, cmd)
    time.sleep(wait)
    return output


def start_component(serial: str, component: str, action: str | None = None, wait: float = 2.0,
                    extras: dict[str, str] | None = None,
                    bool_extras: dict[str, bool] | None = None) -> None:
    """Start an activity by its fully-qualified ``component`` (``package/.Activity`` or ``package/package.Activity``).

    Unlike :func:`start_action` (which always targets the main activity) this can open a
    specific secondary activity such as the settings screen. An optional custom intent
    ``action`` is added, ``extras`` are delivered as string extras (``--es``) for
    activities that pick their content from one — ``SettingsActivity`` takes the settings
    fragment class in its ``FRAGMENT`` extra — and ``bool_extras`` as boolean extras
    (``--ez``), which is how ``ReadingActivity`` is told its URL names a saved file
    (``ReadingUrl`` + ``FileUrl``). Waits ``wait`` seconds before returning.
    """
    cmd = ["shell", "am", "start", "-n", component]
    if action:
        cmd += ["-a", action]
    for key, value in (extras or {}).items():
        cmd += ["--es", key, value]
    for key, value in (bool_extras or {}).items():
        cmd += ["--ez", key, "true" if value else "false"]
    _adb(serial, cmd)
    time.sleep(wait)


# --- Device notification (optional test progress indicator) ----------------

# ``cmd notification post`` posts as the shell uid on channel ``shell_cmd``;
# re-posting the same tag updates the notification in place, so a run always
# owns exactly one notification.
NOTIFY_PKG = "com.android.shell"
NOTIFY_TAG = "fulguris-test-run"
NOTIFY_ID = 2020
NOTIFY_TITLE = "Fulguris tests"


def post_test_notification(serial: str, text: str) -> None:
    """Post/replace the single device notification that shows test progress.

    Called once per test (and for start/finish) by the runner with ``--notify``;
    the same tag is re-posted so the notification text updates in place rather
    than stacking one notification per test.
    """
    text = text.replace("'", "")
    _adb(serial, ["shell", f"cmd notification post -t '{NOTIFY_TITLE}' {NOTIFY_TAG} '{text}'"])


def dismiss_test_notification(serial: str) -> None:
    """Cancel the test-progress notification posted by :func:`post_test_notification`.

    ``cmd notification`` has no cancel subcommand, so this calls
    ``INotificationManager.cancelNotificationWithTag(pkg, opPkg, tag, id, userId)``
    directly via ``service call``. That is binder transaction 8 — the position of
    the method in the AIDL, verified identical on Android 13 and 16. Best effort:
    a notification left over from a crashed run is harmless and the next run
    dismisses it before posting its own.
    """
    _adb(serial, ["shell",
                  f"service call notification 8 s16 {NOTIFY_PKG} s16 {NOTIFY_PKG} "
                  f"s16 {NOTIFY_TAG} i32 {NOTIFY_ID} i32 0"])


def view_present(serial: str, view_id: str) -> bool:
    """Fast check whether a view with the given resource id is in the top activity.

    Uses `dumpsys activity top` (~0.2s) instead of a full uiautomator dump
    (1-3s). Matches the `app:id/<view_id>` token in a view line.
    """
    out = _adb(serial, ["shell", "dumpsys", "activity", "top"])
    return f"app:id/{view_id}" in out


#: View ids that prove the browser's main screen is inflated. ``search`` is the legacy
#: native address bar (hidden by createToolbar, but still inflated) and
#: ``toolbar_compose_view`` is the Compose bar that replaced it — either one means the
#: toolbar exists and the screen can take input.
MAIN_UI_IDS = ("toolbar_compose_view", "search")


def main_ui_present(serial: str) -> bool:
    """Fast check that the main browser screen is up (either address-bar generation)."""
    out = _adb(serial, ["shell", "dumpsys", "activity", "top"])
    return any(f"app:id/{i}" in out for i in MAIN_UI_IDS)


def settle(serial: str, package: str, timeout: float = 60.0) -> bool:
    """Wait until the app is in the foreground and its main UI is ready.

    Launches the app if it is not already foregrounded. Returns True once the
    address bar is present in the view hierarchy, which means the main
    browser screen is up and can receive input. Slow devices (e.g. an Android
    TV over network adb) need this; a fixed sleep is not reliable.
    """

    def ready() -> bool:
        if foreground_package(serial) != package:
            _start_app(serial, package)
            return False
        try:
            return main_ui_present(serial)
        except Exception:  # noqa: BLE001 - adb hiccup, keep polling
            return False

    return wait_until(ready, timeout, interval=0.5)


def launch(serial: str, package: str, wait: float = 5.0) -> None:
    _start_app(serial, package)
    if not settle(serial, package):
        print(f"WARNING: {package} did not settle on {device_label(serial)}")


def restart(serial: str, package: str, wait: float = 5.0) -> None:
    global TABS_OPENED
    force_stop(serial, package)
    time.sleep(0.5)
    launch(serial, package, wait)
    # A fresh launch restores the previous session, so any tabs this test
    # "opened" before the restart no longer exist; only count tabs opened
    # after it (keeps the runner's end-of-test cleanup accurate).
    TABS_OPENED = 0


def focused_activity(serial: str) -> str:
    """The component of the window that has input focus ("" when nothing is focused).

    This is the reliable answer to "will a key event reach the address bar?" —
    `dumpsys activity top` is no good for it: that lists every task (settings first, the
    launcher second, ...), so its first ACTIVITY line is just the bottom-most task.
    Fulguris shows a separate SplashActivity window during a cold start and keys sent
    while it holds focus are swallowed, so anything about to type must check this.
    """
    out = _adb(serial, ["shell", "dumpsys", "window"])
    for line in out.splitlines():
        line = line.strip()
        if line.startswith("mCurrentFocus=") and "Window{" in line:
            inner = line.split("Window{", 1)[1].rstrip("}").strip()
            parts = inner.split()
            return parts[-1] if len(parts) >= 2 else ""
    return ""

def _ensure_foreground(serial: str, package: str) -> None:
    """Bring the app back to the foreground, or refuse to type anywhere.

    An OEM kill mid-run (the MIUI phone really does this: dumpsys activity exit-info
    shows LOW_MEMORY exits with ~370 MB PSS during the blob tests) leaves the launcher —
    or whatever app the user last opened — in front. enter_edit then sends KEYCODE_SEARCH
    *to that app*, which happily opens its own search UI (the Google app does, with a
    focused field and the IME up), so the URL is typed into a stranger and every later
    assertion reads the wrong screen. Observed exactly that during a security run: 50 KB
    of com.google.android.googlequicksearchbox nodes instead of the page.

    Cheap (one dumpsys) and only fires when the app is genuinely gone from the top.
    """
    top = foreground_package(serial)
    if top == package:
        return
    print(f"WARNING: {package} is not foreground on {serial} (top is {top!r}); relaunching")
    # Three tries, HOME between them: a surface that traps input focus (the Google app's
    # search UI opened over the browser) keeps the browser's task behind a dialog, so a
    # plain start can be accepted while the focus stays put. HOME dismisses that surface.
    # Each attempt allows 8 s rather than trusting a fixed 2 s sleep - the window manager
    # on the MIUI phone takes several seconds to resume a task under memory pressure.
    for attempt in range(3):
        if attempt:
            key(serial, KEY_HOME, 0.6)
        launch(serial, package)
        if wait_until(lambda: foreground_package(serial) == package, 8.0, 0.5):
            return
    top = foreground_package(serial)
    raise RuntimeError(
        f"{package} could not be brought to the foreground on {serial} "
        f"(top is {top!r}); refusing to type into whatever is in front"
    )


def enter_edit(serial: str, attempts: int = 3, package: str | None = None) -> None:
    """Open the address bar for typing, with the caret in its text field.

    The Compose bar has no navigation-focus state: the only editable surface is the
    full-screen search overlay, and KEYCODE_SEARCH opens it (the activity routes that
    key there — the same path as tapping the pill). The overlay pre-fills its field
    with the current URL but does NOT select it, so a caller that means to *replace*
    the text must clear_field() first; navigate() does exactly that.

    Retries, then raises. A single KEYCODE_SEARCH is silently swallowed now and then
    (a page still loading, a transient focus state), and the old version then returned
    as if the overlay were open — so the caller's ``input text`` went to the *page*
    instead, navigating to whatever the keystrokes spelled or activating a focused
    toolbar control. That is what produced the random facebook/netflix pages during a
    test run. Failing loudly is what keeps that from silently corrupting a test.

    Patience is deliberate: right after a cold start the app's main thread is busy
    restoring the session and the first keys are simply dropped. Measured on the MIUI
    test phone, the overlay only opened **15-20 s** after a force-stop + start, so a
    short retry loop (the old one gave up after ~20 s) failed exactly when a test had
    just launched the app; under memory pressure a launch can swallow keys for a
    minute or more. ``attempts`` therefore scales the deadline, not the retries: each
    attempt gets 60 s of pressing before the whole thing is declared broken.

    The loop polls with dumpsys only (``search_overlay_present(deep=False)`` +
    ``ime_shown``): a uiautomator dump that is failing retries for minutes, so polling
    it once per press consumed the entire deadline in failed dumps instead of presses.
    """
    # Let a cold-start splash finish first: keys pressed while SplashActivity holds the
    # focused window are swallowed (see focused_activity()).
    if not wait_until(lambda: (c := focused_activity(serial)) and "SplashActivity" not in c,
                      90.0, 1.0):
        print(f"WARNING: SplashActivity holds the focus on {device_label(serial)}; "
              f"pressing the search key anyway")
    deadline = time.monotonic() + 60.0 * max(1, attempts)
    presses = 0
    while time.monotonic() < deadline:
        # Tap the pill BEFORE the first SEARCH press. KEYCODE_SEARCH is a global key: when
        # the browser is not the focused window the Google app claims it, opens its own
        # search UI over the browser and then eats every later keystroke (measured on the
        # MIUI phone: googleapp_search_box holding the typed URL, browser behind it). A tap
        # on our own pill cannot reach another app, so it is tried first and every fifth
        # round after that (finding the pill costs a dump, the slowest call in this loop).
        if presses % 5 == 0:
            center = field_center(serial)
            if center:
                tap(serial, center[0], center[1], 1.0)
                if _edit_mode_ready(serial):
                    return
        presses += 1
        key(serial, KEY_SEARCH, 1.0)  # opens the overlay + focuses its field
        if _edit_mode_ready(serial):
            return
        if package:
            _ensure_foreground(serial, package)
        time.sleep(1.0)
    raise RuntimeError(
        f"could not open the address field for editing on {serial} "
        f"({presses} search presses over {60.0 * max(1, attempts):.0f} s; "
        f"overlay={search_overlay_present(serial, deep=False)}, "
        f"ime_shown={ime_shown(serial)}, "
        f"focus={focused_activity(serial)!r})"
    )


def _edit_mode_ready(serial: str) -> bool:
    """True once the search overlay is up and its field is the one receiving keys.

    The overlay check rides on ``dumpsys activity top`` (reliable), while focus comes
    from uiautomator *or* the IME visibility — both are accepted because uiautomator
    dumps intermittently come back empty on this device.
    """
    return wait_until(
        lambda: search_overlay_present(serial, deep=False)
        and (ime_shown(serial) or field_focused(serial, attempts=1)),
        5.0,
        0.4,
    )


# Whether navigate() (when called without an explicit reset=...) restarts the
# app first. The test runner sets this via reset_between_tests() based on its
# --restart flag: no restart by default (faster), restart per test on request.
RESTART_BETWEEN_TESTS = True

# Whether the runner auto-closes the tabs a test created (see TABS_OPENED).
# Closing is pure hygiene — the tab count has NO performance impact (Fulguris
# runs hundreds fine) — but tests should leave the app as they found it.
# --keep-tabs turns the auto-close off.
KEEP_TABS = False


# Number of tabs the current test has opened via navigate(). The runner resets
# this before each test and closes them again afterwards (hygiene — see
# KEEP_TABS). A typed URL opens a new tab by default (urlInNewTab), so each
# navigate() adds one.
TABS_OPENED = 0


def reset_between_tests(restart: bool) -> None:
    """Set whether navigate() without an explicit reset= restarts the app."""
    global RESTART_BETWEEN_TESTS
    RESTART_BETWEEN_TESTS = restart


def set_keep_tabs(keep: bool) -> None:
    """Set whether the runner leaves test-created tabs open (default: close them)."""
    global KEEP_TABS
    KEEP_TABS = keep


def reset_tab_counter() -> None:
    """Reset the per-test opened-tab count (called by the runner before each test)."""
    global TABS_OPENED
    TABS_OPENED = 0


def note_tab_opened() -> None:
    """Record that the current test opened a tab outside of navigate()

    (e.g. by typing a URL + ENTER or opening a suggestion, both of which open
    a new tab by default). Keeps the runner's end-of-test closing exact — it
    must never close more tabs than the test created.
    """
    global TABS_OPENED
    TABS_OPENED += 1


def navigate(serial: str, package: str, url: str, reset: bool | None = None) -> None:
    """Load the given URL, replacing whatever the edit field already holds.

    Waits for the app to be foregrounded and settled before sending any keys.
    When ``reset`` is None, the suite-wide default (see reset_between_tests)
    decides: restart the app for a clean, deterministic state, or just settle
    on the already-running app (faster, but leaves the previous tab/page state
    in place — only safe in tests that do not depend on a fresh launch).

    In no-restart mode the address field is first returned to the unfocused
    label state (back: hide keyboard / cancel edit / leave the field) so the
    previous test's field state cannot leak into the URL typing below.

    A typed URL opens a NEW tab by default (urlInNewTab), so this increments
    the runner's tab counter; the runner closes those tabs again after the test
    unless --keep-tabs is set. Closing is cheap (CTRL+W only, no uiautomator).
    """
    global TABS_OPENED
    if (RESTART_BETWEEN_TESTS if reset is None else reset):
        restart(serial, package)
    else:
        settle(serial, package)
        _ensure_foreground(serial, package)
        for _ in range(3):
            # Cheap, dumpsys-only probe: uiautomator dumps can stall for minutes while
            # the app is still starting, and this loop runs before every navigation.
            if not search_overlay_present(serial, deep=False):
                break
            key(serial, KEY_BACK, 0.8)
    enter_edit(serial)
    # Type, then prove the field holds exactly the URL before submitting. CTRL+A
    # occasionally lands before the IME attaches to the Compose field, so the typed
    # text is appended to the prefilled URL (".cx.com", "https://x.comapex://home")
    # and ENTER then navigates somewhere nobody asked for — the cause of the random
    # facebook/netflix pages seen during a run. Retry the replace instead of
    # submitting a guess.
    target = url.strip()
    typed = ""
    blind_submit = False
    for _ in range(3):
        _ensure_foreground(serial, package)
        enter_edit(serial, package=package)
        clear_field(serial)  # the overlay pre-fills the URL without selecting it
        type_text(serial, url, 0.4)
        top = foreground_package(serial)
        if top != package:
            # A key handed the foreground to another app mid-type (the Google app takes a
            # stray SEARCH press on the MIUI phone), so the URL went into its box. Reading
            # it back would compare a stranger's field; take the app back and retype.
            print(f"WARNING: {package} lost the foreground to {top!r} while typing on "
                  f"{serial}; retrying")
            continue
        typed = _await_field_text(serial, target)
        if typed == target:
            break
        if _typing_surface_verified(serial, package):
            # The dump has no editable node at all (measured on the MIUI phone: overlay
            # VISIBLE, IME up, zero EditText nodes for minutes on end) while every cheap
            # dumpsys signal says the keystrokes had to land in our overlay. That rules
            # out the two failures this guard exists for - text typed into the page, or
            # into another app - so submit instead of failing on an unreadable field.
            print(f"WARNING: cannot read the address field on {serial} (dump without an "
                  f"editable node); submitting on overlay+IME evidence")
            blind_submit = True
            break
        time.sleep(0.3)
    if typed != target and not blind_submit:
        # Say which of the three cheap signals was missing: the bare "field holds ''"
        # message cannot distinguish a blind dump from a lost foreground or a dead IME.
        fg = foreground_package(serial)
        overlay = search_overlay_present(serial, deep=False)
        ime = ime_shown(serial)
        raise RuntimeError(
            f"could not type {url!r} into the address field on {serial} "
            f"(field holds {typed!r}, foreground={fg!r}, overlay_visible={overlay}, "
            f"ime_shown={ime}); refusing to press ENTER and navigate randomly"
        )
    key(serial, KEY_ENTER, 3.0)
    TABS_OPENED += 1


def _typing_surface_verified(serial: str, package: str) -> bool:
    """True when dumpsys proves the keystrokes went into our search overlay.

    Only cheap, reliable signals: the browser owns the foreground, the Compose overlay
    reports VISIBLE in "dumpsys activity top", and the IME is attached (its window is up
    with a non-zero height). With all three true the keys cannot have reached the page or
    another app, which is what navigate()'s text guard exists to prevent.
    """
    return (foreground_package(serial) == package
            and search_overlay_present(serial, deep=False)
            and ime_shown(serial))


def _await_field_text(serial: str, target: str, timeout: float = 4.0) -> str:
    """Read the address field until it holds "target", or give up after the timeout.

    A long URL does not always land in one piece: the IME commits it in chunks, so a read
    taken a fixed 0.4 s after "input text" can catch a contiguous *slice* of it (measured
    on the MIUI phone: a 60-character URL read back as "localhost:8899"). That is slow
    text delivery, not a lost keystroke - re-reading settles it, while treating the slice
    as the final value made navigate() retype three times and then fail the test.
    """
    deadline = time.monotonic() + timeout
    typed = field_text(serial).strip()
    reads = 1
    while typed != target and time.monotonic() < deadline and reads < 4:
        time.sleep(0.4)
        typed = field_text(serial, attempts=1).strip()
        reads += 1
    return typed


def clear_field(serial: str) -> None:
    """Select the whole focused field so the next typed text replaces it.

    The search overlay pre-fills its text field with the current URL and leaves the
    caret at the *start*, so typing without selecting first prepends:
    ``input text example.org`` on a prefilled field yields
    ``example.orghttps://kitsu.app/explore/anime`` and Enter reloads the same page.

    Select-all (CTRL+A) then typing is what the native address bar used to do on
    entering edit mode, and it is one adb round trip. Deleting character by character
    is not an option here: this device's ``input`` does **not** support the
    ``keyevent -n <count>`` repeat flag (it sends a single key instead), so a delete
    burst silently removed one character and the typed URL was appended to the rest.
    """
    _adb(serial, ["shell", "input", "keycombination", "113", "29"])  # CTRL_LEFT + A
    time.sleep(0.2)


def key(serial: str, keycode: int, wait: float = 0.5) -> None:
    _adb(serial, ["shell", "input", "keyevent", str(keycode)])
    time.sleep(wait)


# --- Keeping the device awake -------------------------------------------------
# A phone left plugged in and untouched drops into Doze (mWakefulness=Dozing) mid-run.
# While dozing, injected keys are swallowed and uiautomator/dumpsys return an empty
# hierarchy, so every assertion reads '' / False and tests fail for reasons that have
# nothing to do with the app (observed on the PHK110: a fully black screencap with the
# search overlay "missing" and the address field empty). The runner therefore forces
# the device awake for the duration of a run.

KEY_WAKEUP = 224


def wakefulness(serial: str) -> str:
    """The device's wake state: ``Awake``, ``Dozing``, ``Asleep`` or ``""`` if unknown."""
    out = _adb(serial, ["shell", "dumpsys", "power"], timeout=30)
    m = re.search(r"mWakefulness=(\w+)", out)
    return m.group(1) if m else ""


def ensure_awake(serial: str) -> bool:
    """Wake the device if it is dozing/asleep. True if a wake-up was needed."""
    if wakefulness(serial) in ("Awake", ""):
        return False
    _adb(serial, ["shell", "input", "keyevent", str(KEY_WAKEUP)])
    _adb(serial, ["shell", "wm", "dismiss-keyguard"], timeout=30)
    for _ in range(10):
        time.sleep(0.3)
        if wakefulness(serial) == "Awake":
            return True
    return False


def keep_awake(serial: str, enabled: bool) -> bool:
    """Hold the device awake for a run (``svc power stayon`` + no Doze).

    Returns the setting's previous state so the caller can restore it; passing
    ``enabled=False`` restores "don't stay on" and re-enables Doze.
    """
    previous = "1" == _adb(
        serial, ["shell", "settings", "get", "global", "stay_on_while_plugged_in"], timeout=30
    ).strip()
    if enabled:
        _adb(serial, ["shell", "svc", "power", "stayon", "true"], timeout=30)
        _adb(serial, ["shell", "dumpsys", "deviceidle", "disable"], timeout=30)
    else:
        _adb(serial, ["shell", "svc", "power", "stayon", "false"], timeout=30)
        _adb(serial, ["shell", "dumpsys", "deviceidle", "enable"], timeout=30)
    return previous


def key_longpress(serial: str, keycode: int, wait: float = 0.8) -> None:
    """Send a system long-press key event (sets FLAG_LONG_PRESS).

    Used to drive the cursor toggle hotkey (KEYCODE_MEDIA_FAST_FORWARD) over adb.
    The cursor controller honors FLAG_LONG_PRESS as a secondary trigger alongside its own
    hold timer, so this reliably flips the cursor on/off.

    Note: the key is held for the *system* long-press timeout only (~400-500 ms), which is
    inside the "hesitant click" territory — use :func:`key_hold` for a deliberate, arbitrary
    hold.
    """
    _adb(serial, ["shell", "input", "keyevent", "--longpress", str(keycode)])
    time.sleep(wait)


_api_levels: dict = {}


def _api_level(serial: str) -> int:
    """The device's API level, cached per serial (one extra shell round trip per run)."""
    if serial not in _api_levels:
        _api_levels[serial] = int(_adb(serial, ["shell", "getprop", "ro.build.version.sdk"]).strip() or 0)
    return _api_levels[serial]


def key_hold(serial: str, keycode: int, ms: int, wait: float = 0.3) -> None:
    """Press and hold a key for ``ms`` milliseconds, then release it.

    Unlike :func:`key_longpress` (which is capped at the system long-press timeout), this
    holds for an *arbitrary* duration, so a test can produce either a deliberately
    hesitant-but-short press or a deliberate long hold.

    The call blocks for the hold duration (both paths do):

    - Android 14+ (API 34): ``input keyevent --duration <ms>``.
    - Older: ``input keycombination -t <ms> <CTRL_LEFT> <key>`` — a single-key chord held
      for ``ms``; CTRL_LEFT is an inert partner (the app tracks it only for the CTRL+TAB
      shortcut, which needs a TAB key event that never happens here).
    """
    if _api_level(serial) >= 34:
        _adb(serial, ["shell", "input", "keyevent", "--duration", str(ms), str(keycode)], timeout=max(30, ms // 1000 + 5))
    else:
        _adb(serial, ["shell", "input", "keycombination", "-t", str(ms), str(KEY_CTRL_LEFT), str(keycode)], timeout=max(30, ms // 1000 + 5))
    time.sleep(wait)


def tap(serial: str, x: int, y: int, wait: float = 0.7) -> None:
    _adb(serial, ["shell", "input", "tap", str(x), str(y)])
    time.sleep(wait)


def swipe(serial: str, x1: int, y1: int, x2: int, y2: int, ms: int = 300, wait: float = 0.8) -> None:
    """Drag from ``(x1, y1)`` to ``(x2, y2)`` over ``ms`` milliseconds (scroll/fling)."""
    _adb(serial, ["shell", "input", "swipe", str(x1), str(y1), str(x2), str(y2), str(ms)])
    time.sleep(wait)


def cursor_teleport(serial: str, package: str, x: float, y: float, wait: float = 0.6) -> None:
    """Teleport the on-screen cursor to screen point ``(x, y)`` (debug builds only).

    The cursor overlay is the top-most child of the root and is laid out at the screen origin,
    so overlay-local coordinates equal screen coordinates — no DPI / offset math. A D-pad press
    count can't deterministically land the cursor over a specific control across devices (the
    per-press step is DPI-dependent and key events get dropped over network adb), so tests use
    this to place it exactly over a control and then exercise the confirm key / hover against it.
    No-op on release builds (the receiver is not registered there).
    """
    action = f"{package}.action.cursor_test_teleport"
    _adb(serial, [
        "shell", "am", "broadcast",
        "-p", package,
        "-a", action,
        "--ef", "x", str(float(x)),
        "--ef", "y", str(float(y)),
    ])
    time.sleep(wait)


# Meta / combo key codes for key_combination.
KEY_CTRL_LEFT = 113
KEY_TAB = 61


def key_combination(serial: str, *keycodes: int, wait: float = 0.6) -> None:
    """Send a chord of keys pressed together (e.g. CTRL+TAB).

    Uses `input keycombination` (Android 10+), which is the only reliable way to
    deliver a modified key like CTRL+TAB over adb; plain `input keyevent` cannot
    hold a modifier down across another key.
    """
    _adb(serial, ["shell", "input", "keycombination", *[str(k) for k in keycodes]])
    time.sleep(wait)


def ctrl_tab(serial: str, wait: float = 0.9) -> None:
    """Switch to the next/most-recent tab with CTRL+TAB, as a keyboard user would."""
    key_combination(serial, KEY_CTRL_LEFT, KEY_TAB, wait=wait)


KEY_CTRL_W = 51  # CTRL+W closes the current tab


def close_tabs(serial: str, count: int, wait: float = 0.9) -> None:
    """Close ``count`` tabs with CTRL+W. Cheap: key chords only, no uiautomator.

    Pure session hygiene — the tab count has no performance impact — it just
    keeps tests from leaving a pile-up behind (the session persists tabs).
    """
    for _ in range(count):
        key_combination(serial, KEY_CTRL_LEFT, KEY_CTRL_W, wait=wait)


def tab_count(serial: str) -> int | None:
    """The number of open tabs, read from the Compose tab button's description.

    The tab button reads ``Tabs, 3 open tabs. Double-tap to switch tabs.`` — a
    cheap way to learn the session size without opening the switcher.
    """
    for n in nodes(serial):
        m = re.match(r"Tabs, (\d+) open tab", n.desc or "")
        if m:
            return int(m.group(1))
    return None


def close_all_tabs(serial: str, wait: float = 1.5, attempts: int = 3) -> bool:
    """Close every open tab from the Compose tab switcher, leaving a single home tab.

    The device's session persists across runs and belongs to whoever used the app
    last, so a leftover page can redirect (or open a popunder) and steal the current
    tab *while a test is navigating* — the label test then reads another site's
    domain. Starting from one home tab is what makes navigation deterministic.

    The switcher button is read from a uiautomator dump, so it is only there while
    the app has a window: a killed or backgrounded app, or a dump that races a
    window transition, reads as "no switcher". ``attempts`` re-dumps a few times
    before giving up, because the alternative — reporting failure on the first
    empty dump — silently skips the reset and hands the next test the previous
    session's tabs. Returns False only if the switcher (or its Close All button)
    is still missing after every attempt.
    """
    button = None
    for attempt in range(max(1, attempts)):
        # One dump per attempt: a dump costs seconds over wireless adb, so reading
        # the count and the button separately would double the reset's cost.
        dump = nodes(serial)
        count = next((int(m.group(1)) for n in dump
                      for m in [re.match(r"Tabs, (\d+) open tab", n.desc or "")] if m), None)
        if count == 1:
            return True
        button = next((n for n in dump if n.desc.startswith("Tabs, ")), None)
        if button and button.bounds:
            break
        button = None
        if attempt + 1 < attempts:
            time.sleep(1.0)
    if not button or not button.bounds:
        return False
    tap(serial, (button.bounds[0] + button.bounds[2]) // 2,
        (button.bounds[1] + button.bounds[3]) // 2, wait)
    close_all = next(
        (n for n in nodes(serial)
         if (n.text or "").strip().lower() == "close all"
         or (n.desc or "").strip().lower() == "close all"),
        None)
    if not close_all or not close_all.bounds:
        # Leave the switcher the way we found it.
        key(serial, KEY_BACK, wait)
        return False
    tap(serial, (close_all.bounds[0] + close_all.bounds[2]) // 2,
        (close_all.bounds[1] + close_all.bounds[3]) // 2, wait)
    return True

# --- Raw input-device injection --------------------------------------------
# For driving input that `input keyevent` cannot: a gamepad's virtual D-pad (an
# ABS_HAT axis) or analog sticks. `getevent -pl` lists the input nodes and their
# capabilities; `sendevent` injects raw events into one.

EV_KEY, EV_ABS, EV_SYN = 0x01, 0x03, 0x01
SYN_REPORT = 0x00
ABS_HAT0X, ABS_HAT0Y = 0x16, 0x17


def input_devices(serial: str) -> list[tuple[str, str]]:
    """The device input nodes as ``[(node_path, name), ...]`` (from ``getevent -pl``)."""
    out = _adb(serial, ["shell", "getevent", "-pl"], timeout=30)
    devices: list[tuple[str, str]] = []
    node: str | None = None
    for line in out.splitlines():
        s = line.strip()
        if s.startswith("add device"):
            node = s.rsplit(":", 1)[1].strip()
        elif node and s.startswith("name:"):
            devices.append((node, s.split(":", 1)[1].strip().strip('"')))
            node = None
    return devices


def find_input_node(serial: str, name: str) -> str | None:
    """The input node (``/dev/input/eventN``) of the first device whose name contains ``name``."""
    for node, dev in input_devices(serial):
        if name.lower() in dev.lower():
            return node
    return None


def _inject_hat(serial: str, node: str, x: int, y: int) -> None:
    """Set the hat axis to (x, y) in one shell round trip."""
    def ev(t: int, code: int, val: int) -> str:
        return f"sendevent {node} {t:04x} {code:04x} {val & 0xffff:04x}"
    _adb(serial, ["shell", " && ".join(
        [ev(EV_ABS, ABS_HAT0X, x), ev(EV_ABS, ABS_HAT0Y, y), ev(EV_SYN, SYN_REPORT, 0)]
    )], timeout=20)


def inject_hat_press(serial: str, node: str, x: int, y: int = 0, wait: float = 0.8) -> None:
    """Push a gamepad D-pad hat (ABS_HAT0X/0Y, -1..1) one step and release it.

    The input reader turns the hat axis into a virtual D-pad key press (one DOWN/UP
    pair, no auto-repeat), so this delivers a D-pad key event *from that device* —
    something `input keyevent` cannot do. One shell round trip per half.
    """
    _inject_hat(serial, node, x, y)
    time.sleep(0.15)  # let the down propagate, then release
    _inject_hat(serial, node, 0, 0)
    time.sleep(wait)


def inject_hat_hold(serial: str, node: str, x: int, y: int, hold: float, wait: float = 0.5) -> None:
    """Hold a gamepad D-pad hat pushed for ``hold`` seconds, then release it.

    The input reader keeps the virtual D-pad key DOWN for the whole hold (no
    auto-repeat), which is exactly what the app's continuous movement expects.
    """
    _inject_hat(serial, node, x, y)
    time.sleep(hold)
    _inject_hat(serial, node, 0, 0)
    time.sleep(wait)


def open_tab_switcher(serial: str, wait: float = 1.0) -> bool:
    """Open the tab list by tapping the toolbar tabs button. Returns False if absent."""
    n = find_node(serial, ":id/tabs_button")
    if not n or not n.bounds:
        for nd in nodes(serial):
            if nd.desc and nd.desc.startswith("Tabs, ") and nd.bounds:
                n = nd
                break
    if not n or not n.bounds:
        return False
    x1, y1, x2, y2 = n.bounds
    tap(serial, (x1 + x2) // 2, (y1 + y2) // 2, wait)
    return True


def tab_entries(serial: str) -> list[tuple[str, tuple[int, int]]]:
    """(title, center) for each tab row in the open tab switcher."""
    result: list[tuple[str, tuple[int, int]]] = []
    found = nodes(serial)
    for nd in found:
        if nd.resource_id.endswith("textTab") and nd.bounds:
            x1, y1, x2, y2 = nd.bounds
            result.append((nd.text, ((x1 + x2) // 2, (y1 + y2) // 2)))
    if result:
        return result
    for nd in found:
        if nd.desc == "New Tab" and nd.bounds:
            x1, y1, x2, y2 = nd.bounds
            result.append(("New Tab", ((x1 + x2) // 2, (y1 + y2) // 2)))
        elif nd.desc and nd.desc.startswith("Tab: ") and nd.bounds:
            x1, y1, x2, y2 = nd.bounds
            result.append((nd.desc, ((x1 + x2) // 2, (y1 + y2) // 2)))
    return result




def type_text(serial: str, text: str, wait: float = 0.5) -> None:
    _adb(serial, ["shell", "input", "text", text.replace(" ", "%s")])
    time.sleep(wait)


#: Per-attempt budget for ``uiautomator dump``. Generous on purpose: wireless adb plus a
#: large Compose hierarchy can take 15-40 s, and a timed-out dump is worse than a slow one.
DUMP_TIMEOUT = 60

#: Wait between dump attempts, by attempt index.
#:
#: A dump fails for reasons that clear on their own: ``null root node`` while a window
#: animates, and — on memory-tight MIUI builds — a SIGKILL of the ``app_process`` dump
#: (``rc=137``). Both are transient, so retrying 0.4 s apart just re-hits the same
#: pressure; the waits widen instead.
#:
#: The kill rate is the reason for the length of this ladder. Measured on the Redmi test
#: phone it drifts from "one attempt in four" up to roughly one in two — and it is a
#: property of the device, not of what is on screen (the launcher in front and a Compose
#: screen in front both kill about half). At one-in-two, 5 attempts still leave ~3% of
#: dumps empty, and a single test takes half a dozen dumps, so the suite goes red for
#: reasons that have nothing to do with the app. 8 attempts put that under ~0.4%.
_DUMP_BACKOFF = (0.5, 1.0, 2.0, 3.0, 4.0, 5.0, 6.0)


def _clear_stale_ui_automation(serial: str) -> None:
    """Kill an orphaned ``uiautomator dump`` that still owns the UiAutomation slot.

    Only one UiAutomation service can be registered at a time. A dump whose host
    process went away (a timed-out test, a closed terminal, a killed agent) keeps the
    registration, so every later dump exits with ``UiAutomationService ... already
    registered!``. ``adb`` still reports success, the ``rm`` above removed the file,
    and the caller silently gets an EMPTY hierarchy — which to a test looks exactly
    like "the feature is not there". Clearing the leftovers first is cheap (~70 ms).
    """
    try:
        # SIGKILL, not the default SIGTERM, and matched on the bare class prefix: a dump
        # that is wedged mid-walk ignores TERM, and the registration is only released
        # when the holder actually dies. The observed symptom of a survivor is every
        # later attempt dying instantly with "UiAutomationService ... already
        # registered!", which no amount of backoff clears.
        _adb(serial, ["shell", "pkill", "-9", "-f", "com.android.commands.uiautomator"],
             timeout=15)
    except Exception:  # noqa: BLE001 - best effort, the dump retry still applies
        pass


def dump_ui(serial: str, attempts: int = 8) -> str:
    """Dump the UI hierarchy, never returning a dump left over from an earlier call.

    ``uiautomator dump`` only writes its file on success: when it fails (no idle root
    node right after a launch, a busy WebView, a transient adb hiccup) it leaves the
    previous ``/sdcard/w.xml`` in place, so a plain ``cat`` silently returns a STALE
    hierarchy — the state from a second (or a test run) ago. That is the failure mode
    behind tests that pass alone and fail in a suite: the assertion ran against the
    previous state. Remove the file first so a failed dump is visible, and retry it.

    A kill mid-dump (MIUI memory pressure) leaves the UiAutomation slot registered, so
    each retry clears leftovers first and waits ``_DUMP_BACKOFF`` — fast retries just
    re-hit the pressure that caused the failure.
    """
    _clear_stale_ui_automation(serial)
    remote = "/sdcard/w.xml"
    xml = ""
    for attempt in range(attempts):
        if attempt:
            # A dump that failed can leave its own registration behind; clear it or
            # every retry dies with "already registered" and returns an empty tree.
            _clear_stale_ui_automation(serial)
        _adb(serial, ["shell", "rm", "-f", remote])
        try:
            # Accessibility dumps are slow on some devices — a big Compose screen over
            # wireless adb takes 15-40 s, which the old 30 s cut-off turned into a hard
            # TimeoutExpired for a dump that was about to succeed. Retry instead.
            _adb(serial, ["shell", "uiautomator", "dump", remote], timeout=DUMP_TIMEOUT)
        except Exception:
            if attempt + 1 < attempts:
                time.sleep(_DUMP_BACKOFF[min(attempt, len(_DUMP_BACKOFF) - 1)])
            continue
        xml = _adb(serial, ["shell", "cat", remote])
        if xml.lstrip().startswith("<?xml"):
            return xml
        if attempt + 1 < attempts:
            time.sleep(_DUMP_BACKOFF[min(attempt, len(_DUMP_BACKOFF) - 1)])
    # Never let a failed dump masquerade as "this screen has no nodes": every
    # caller would then assert against an empty hierarchy and report a feature as
    # missing. Say it out loud instead.
    print(f"WARNING: uiautomator dump failed on {serial} after {attempts} attempts "
          f"(returning {len(xml)} bytes)", file=sys.stderr)
    return xml


@dataclass
class Node:
    resource_id: str
    cls: str
    text: str
    desc: str
    focused: bool
    bounds: tuple[int, int, int, int] | None
    checked: bool = False
    selected: bool = False
    clickable: bool = False


def _parse_bounds(value: str) -> tuple[int, int, int, int] | None:
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", value or "")
    if not m:
        return None
    return tuple(int(g) for g in m.groups())  # type: ignore[return-value]


def _node_from(el) -> Node:
    return Node(
        resource_id=el.get("resource-id", ""),
        cls=el.get("class", ""),
        text=el.get("text", ""),
        desc=el.get("content-desc", ""),
        focused=el.get("focused", "false") == "true",
        bounds=_parse_bounds(el.get("bounds", "")),
        checked=el.get("checked", "false") == "true",
        selected=el.get("selected", "false") == "true",
        clickable=el.get("clickable", "false") == "true",
    )


def nodes(serial: str, skip_subtrees: tuple[str, ...] = (), attempts: int = 8) -> list[Node]:
    """Every accessibility node on screen, parents before children.

    "skip_subtrees" drops whole subtrees by class name. Passing
    ("android.webkit.WebView",) ignores web page content, which matters because the
    browser keeps the home page's WebView in the hierarchy *underneath* the Compose
    home: its greeting and tile nodes are laid out at real coordinates and would
    otherwise pass for on-screen content.
    """
    xml = dump_ui(serial, attempts)
    try:
        root = ET.fromstring(xml)
    except ET.ParseError:
        return []

    def build(el, out: list[Node]) -> None:
        node = _node_from(el)
        out.append(node)
        if node.cls in skip_subtrees:
            return
        for child in el:
            build(child, out)

    result: list[Node] = []
    for child in root.findall("node"):
        build(child, result)
    return result


def find_node(serial: str, id_suffix: str) -> Node | None:
    for n in nodes(serial):
        if n.resource_id.endswith(id_suffix):
            return n
    return None


#: The Compose address bar replaced the native SearchView, so ``:id/search`` no longer
#: exists. The bar has two states, and each exposes the field differently:
#:
#: * resting — one Compose node whose accessible description carries the label::
#:
#:     content-desc="Address: example.com. Secure connection. Double-tap to edit URL, ..."
#:     content-desc="Search or enter address. Double-tap to search."
#:
#: * editing — the full-screen search overlay (``search_compose_view``) holds the only
#:   real text field: a plain ``android.widget.EditText`` with no resource id.
#:
#: ``field_node()`` hides that difference from callers: it returns the overlay's field
#: while editing, and a synthesized node carrying the pill's label while resting.
PILL_DESC_PREFIXES = ("Address: ", "Search or enter address")
SEARCH_OVERLAY_ID = ":id/search_compose_view"

#: Label the resting pill shows when no page is loaded.
RESTING_HOME_LABEL = "Search or enter address"

#: EditText resource ids that belong to *other* apps but still show up in a uiautomator
#: dump, because the dump covers every window. The Google app is the one that matters: a
#: stray KEYCODE_SEARCH opens its search UI over the browser, its box is focused and takes
#: the injected URL, and field_node() then prefers it (focused wins) — so field_text()
#: reports a stranger's text and navigate() refuses to submit. Observed on the MIUI phone
#: as `googleapp_search_box` holding a typed URL with the browser behind it.
_FOREIGN_EDIT_IDS = ("googleapp_search_box", "googlequicksearchbox")


def pill_label(desc: str) -> str:
    """The label from a Compose pill's content-desc.

    ``"Address: example.com. Secure connection. Double-tap to edit URL, ..."`` yields
    ``"example.com"`` — the domain the bar visibly shows for a page.
    """
    if desc.startswith("Address: "):
        return desc[len("Address: "):].split(". ")[0].strip()
    return RESTING_HOME_LABEL


def _is_own_edit(n: Node) -> bool:
    """True for an editable node of the browser, false for another app's text box."""
    if n.cls != "android.widget.EditText" or not n.bounds:
        return False
    return not any(foreign in n.resource_id for foreign in _FOREIGN_EDIT_IDS)


def field_node(serial: str, attempts: int = 8) -> Node | None:
    """The address/search field, as the bar currently exposes it.

    While the overlay is up its text field *is* the field (that is where typing goes);
    otherwise the resting pill is, with its label parsed out of the content-desc.
    Callers never need to know which state they are in — but note that
    ``field_focused()`` therefore means "the overlay has the caret", because the
    resting pill is not an editable control.

    The tree can hold several ``EditText`` nodes at once: the Compose overlay's field,
    the legacy (hidden) SearchView's ``:id/search``, and a zero-height one inside the
    web view. Only one of them is the surface the user types into, so the focused node
    always wins; failing that, a node that actually holds text; failing that, the
    bottom-most one (the overlay field sits at the bottom of the window, the legacy
    bar at the top).
    """
    found = nodes(serial, attempts=attempts)
    overlay_present = any(n.resource_id.endswith(SEARCH_OVERLAY_ID) for n in found)
    legacy_search = any(n.resource_id.endswith(":id/search") for n in found)
    if overlay_present or legacy_search:
        edits = [n for n in found if _is_own_edit(n)]
        focused_edit = next((n for n in edits if n.focused), None)
        if focused_edit is not None:
            return focused_edit
        with_text = [n for n in edits if n.text]
        if with_text:
            return with_text[0]
        if edits:
            return max(edits, key=lambda n: n.bounds[1])

    pills = [n for n in found if n.desc.startswith(PILL_DESC_PREFIXES)]
    if not pills:
        edits = [n for n in found if _is_own_edit(n)]
        return next((n for n in edits if n.focused), edits[0] if edits else None)
    pill = next((n for n in pills if n.focused), pills[0])
    return Node(
        resource_id=pill.resource_id,
        cls=pill.cls,
        text=pill_label(pill.desc),
        desc=pill.desc,
        focused=pill.focused,
        bounds=pill.bounds,
        clickable=pill.clickable,
    )


#: A line of `dumpsys activity top`'s view tree looks like::
#:
#:   android.widget.FrameLayout{dfc9c7e V.E...... ........ 0,0-1240,1665 #7f0a028a app:id/search_overlay_root aid=...
#:
#: The character right after the ``{hash`` is the visibility: V visible, I invisible,
#: G gone. The rest of the token is the focus/attached bitfield Android prints.
def toolbar_visible(serial: str) -> bool:
    """True when the tool bar row is VISIBLE in the top activity's view tree.

    The id is toolbar_include, not toolbar_layout: <include android:id> overrides the id
    of the included layout's root, so the LinearLayout that toolbar_layout names in
    toolbar.xml is the same object the tree reports as toolbar_include. Asking for
    toolbar_layout finds nothing and reads as "hidden" forever (measured: False while
    the pill was on screen with the label showing localhost:8899). doHideToolBar()
    sets that view GONE, so this flag - or the view vanishing from the tree entirely -
    is the authoritative answer, and unlike a uiautomator dump it cannot go blank.
    """
    return view_visible_in_activity_top(serial, "toolbar_include")


def view_visible_in_activity_top(serial: str, id_suffix: str) -> bool:
    """True if a view with this resource id is VISIBLE in the top activity's view tree.

    Unlike ``uiautomator dump``, ``dumpsys activity top`` also lists views that are
    currently GONE, so mere presence is not enough — the visibility flag is checked.
    Used as a fallback when uiautomator returns an empty hierarchy.
    """
    return view_state_in_activity_top(serial, id_suffix) == "visible"


def view_state_in_activity_top(serial: str, id_suffix: str) -> str:
    """``"visible"`` / ``"hidden"`` for this view in the top activity, ``""`` if absent.

    One dumpsys call answers both directions: the visibility flag is authoritative, so
    "the overlay is GONE" needs no uiautomator confirmation.
    """
    name = re.escape(id_suffix.lstrip(":"))
    out = _adb(serial, ["shell", "dumpsys", "activity", "top"], timeout=60)
    m = re.search(r"\{[0-9a-f]+ ([A-Z])[^}]*app:id/%s(?![\w])" % name, out)
    if not m:
        return ""
    return "visible" if m.group(1) == "V" else "hidden"


def search_overlay_present(serial: str, deep: bool = True) -> bool:
    """True if the full-screen search overlay is on screen.

    The answer comes from ``dumpsys activity top``, which reports each view's visibility
    flag: ``search_compose_view`` (the Compose overlay that replaced the native
    suggestion popup) is clearly GONE or VISIBLE there, so both directions are
    authoritative and cost one ~0.3 s dumpsys call.

    ``deep=True`` (the default, for one-off assertions) keeps the old uiautomator second
    opinion for builds that predate the Compose overlay. Pass ``deep=False`` in polling
    loops: a failed uiautomator dump retries for minutes on this device, and a loop that
    probes twice per iteration then burns its whole deadline on dumps instead of acting
    (that is exactly what happened to ``enter_edit`` after a cold start).
    """
    seen_any = False
    for view_id in ("search_compose_view", "search_overlay_root"):
        state = view_state_in_activity_top(serial, view_id)
        if state == "visible":
            return True
        if state:
            seen_any = True
    if seen_any or not deep:
        return False
    return find_node(serial, ":id/search_overlay_card") is not None


def field_focused(serial: str, attempts: int = 8) -> bool:
    n = field_node(serial, attempts)
    return bool(n and n.focused)


def field_text(serial: str, attempts: int = 8) -> str:
    """The address field's text, or "" when the bar exposes no text.

    "" is ambiguous: it means either "the resting pill / an empty field" or "the dump came
    back without the overlay's EditText at all". Callers that must tell those apart check
    the cheap dumpsys signals (overlay visible + IME up) instead of trusting the empty read;
    see navigate(). Pass attempts=1 inside poll loops to skip the deep retry ladder.
    """
    n = field_node(serial, attempts=attempts)
    return n.text if n else ""


def webview_focused(serial: str) -> bool:
    for n in nodes(serial):
        if n.cls == "android.webkit.WebView" and n.focused:
            return True
    return False


def field_center(serial: str) -> tuple[int, int] | None:
    n = field_node(serial)
    if not n or not n.bounds:
        return None
    x1, y1, x2, y2 = n.bounds
    return (x1 + x2) // 2, (y1 + y2) // 2


def ime_shown(serial: str) -> bool:
    """True when the soft keyboard is on screen.

    ``dumpsys input_method`` is the textbook source, but on the MIUI/Android-14 test
    phone that service answers with NOTHING (0 bytes, no error) — so a probe built on
    ``mInputShown`` was permanently False there, which wedged ``enter_edit``: the search
    overlay was up and receiving keys while the harness insisted the field was closed.
    The window manager reports the same fact and does answer:
    ``mInputMethodWindowVisibleHeight`` is the IME height in px (0 when hidden).
    """
    out = _adb(serial, ["shell", "dumpsys", "window"], timeout=40)
    m = re.search(r"mInputMethodWindowVisibleHeight=(\d+)", out)
    if m:
        return int(m.group(1)) > 0
    # Older builds without that line: fall back to the input-method service.
    try:
        im = _adb(serial, ["shell", "dumpsys", "input_method"], timeout=20)
    except Exception:  # noqa: BLE001 - a probe must never raise
        return False
    m = re.search(r"mInputShown=(\w+)", im)
    return bool(m and m.group(1) == "true")


def dropdown_present(serial: str) -> bool:
    """True if a suggestion list popup window is present.

    We look at the window list rather than the view hierarchy because uiautomator does not
    reliably capture the dropdown popup window while the keyboard is up.
    """
    out = _adb(serial, ["shell", "dumpsys", "window", "windows"])
    return "PopupWindow" in out


def screenshot(serial: str, path: str) -> None:
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    with open(path, "wb") as f:
        cmd = [_get_adb_bin(), "-s", serial, "exec-out", "screencap", "-p"]
        f.write(subprocess.run(cmd, capture_output=True).stdout)


def logcat(serial: str, grep: str, clear: bool = False) -> str:
    """Dump the (optionally pre-cleared) device log, keeping only lines matching ``grep``."""
    if clear:
        _adb(serial, ["logcat", "-c"], timeout=15)
    out = _adb(serial, ["logcat", "-d"], timeout=60)
    return "\n".join(l for l in out.splitlines() if grep in l)


def ssl_icon_visible(serial: str) -> bool:
    """True if the SSL status icon in the address bar is currently visible (not GONE).

    uiautomator omits GONE views from the dump, so presence with a non-empty
    bounds box means the icon is shown.
    """
    n = find_node(serial, ":id/search_ssl_status")
    if not n or not n.bounds:
        return False
    w = n.bounds[2] - n.bounds[0]
    h = n.bounds[3] - n.bounds[1]
    return w > 0 and h > 0


# User-friendly product names for known devices, keyed by ro.product.model.
# ro.product.brand gives the vendor ("samsung") but Android exposes no marketing
# name ("Galaxy A22 5G") via getprop, so known models are mapped here.
FRIENDLY_NAMES = {
    "SM-A225F": "Galaxy A22 5G",
    "Pi Compute Module 5 Rev 1.0": "Raspberry Pi 5 TV box",
}


def product_name(model: str) -> str:
    """User-friendly name for a device model, falling back to the model string."""
    return FRIENDLY_NAMES.get(model, model)


def device_label(serial: str) -> str:
    model = _adb(serial, ["shell", "getprop", "ro.product.model"]).strip()
    name = product_name(model)
    return f"{serial} ({name})" if name else serial


# --- Orientation & device configuration ------------------------------------
# Fulguris keeps separate settings per "configuration" (see fulguris.settings.Config
# and Context.configId): orientation + rotation + smallest-width-dp. Foldables get
# distinct configs because smallestScreenWidthDp changes between inner/outer screens.
# The helpers below force the device orientation and report the same triplet so a
# test run can be recorded against the exact configuration it ran in.

# adb user_rotation values (Surface rotation constants).
ROTATION_0 = 0    # natural
ROTATION_90 = 1
ROTATION_180 = 2
ROTATION_270 = 3

# Orientation names accepted by set_orientation / the runner's --orientation flag.
ORIENTATIONS = ("portrait", "landscape", "sensor")


def _int(value: str, default: int = 0) -> int:
    try:
        return int(str(value).strip())
    except (TypeError, ValueError):
        return default


def wm_size(serial: str) -> tuple[int, int]:
    """Physical (natural-orientation) display size in pixels, e.g. (1080, 2340)."""
    out = _adb(serial, ["shell", "wm", "size"])
    m = re.search(r"Physical size:\s*(\d+)x(\d+)", out)
    if not m:
        m = re.search(r"(\d+)x(\d+)", out)
    return (int(m.group(1)), int(m.group(2))) if m else (0, 0)


def wm_density(serial: str) -> int:
    """Display density in dpi (e.g. 420). Falls back to 160 (1x) if unknown."""
    out = _adb(serial, ["shell", "wm", "density"])
    m = re.search(r"Physical density:\s*(\d+)", out)
    if not m:
        m = re.search(r"(\d+)", out)
    return int(m.group(1)) if m else 160


def user_rotation(serial: str) -> int:
    """Current forced display rotation as a 0..3 Surface constant."""
    return _int(_adb(serial, ["shell", "settings", "get", "system", "user_rotation"]), 0)


def auto_rotate(serial: str) -> bool:
    """Whether accelerometer (auto) rotation is enabled."""
    return _int(_adb(serial, ["shell", "settings", "get", "system", "accelerometer_rotation"]), 0) == 1


def orientation_state(serial: str) -> tuple[int, int]:
    """Snapshot (accelerometer_rotation, user_rotation) so it can be restored later."""
    accel = _int(_adb(serial, ["shell", "settings", "get", "system", "accelerometer_rotation"]), 0)
    return accel, user_rotation(serial)


def restore_orientation(serial: str, accel: int, rotation: int) -> None:
    """Restore a state captured by orientation_state()."""
    _adb(serial, ["shell", "settings", "put", "system", "user_rotation", str(rotation)])
    _adb(serial, ["shell", "settings", "put", "system", "accelerometer_rotation", str(accel)])


def set_orientation(serial: str, orientation: str, wait: float = 1.5) -> None:
    """Force the device orientation.

    "portrait"/"landscape" disable auto-rotate and pin the display so the natural
    orientation ends up portrait/landscape respectively (works on both portrait-
    native phones and landscape-native TVs/tablets). "sensor" re-enables
    auto-rotation. Fulguris does not lock orientation, so it simply reconfigures.
    Devices that ignore user_rotation (e.g. a fixed-orientation TV) are left as-is.
    """
    if orientation == "sensor":
        _adb(serial, ["shell", "settings", "put", "system", "accelerometer_rotation", "1"])
        time.sleep(wait)
        return
    if orientation not in ("portrait", "landscape"):
        raise ValueError(f"unknown orientation '{orientation}'")
    phys_w, phys_h = wm_size(serial)
    natural_landscape = phys_w > phys_h
    want_landscape = orientation == "landscape"
    # Rotate 90° from natural when the natural orientation is the opposite one.
    rotation = ROTATION_90 if (want_landscape != natural_landscape) else ROTATION_0
    _adb(serial, ["shell", "settings", "put", "system", "accelerometer_rotation", "0"])
    _adb(serial, ["shell", "settings", "put", "system", "user_rotation", str(rotation)])
    time.sleep(wait)


def smallest_width_dp(serial: str) -> int:
    """Smallest screen width in dp (density-independent), matching Android's swNNN.

    This does not change with rotation, so it distinguishes device/screen classes
    (e.g. a foldable's inner vs outer screen) the same way Fulguris's configId does.
    """
    w, h = wm_size(serial)
    density = wm_density(serial)
    if density <= 0:
        density = 160
    return round(min(w, h) / (density / 160.0))


def device_config(serial: str) -> dict:
    """Describe the device and its current Fulguris-style configuration.

    Returns orientation/rotation/smallest_width_dp plus a ``config_id`` string of
    the form ``landscape-90-sw360`` mirroring fulguris.settings.Config ids (minus
    the ``[Config]`` file prefix), so runs can be grouped and compared per config.
    """
    phys_w, phys_h = wm_size(serial)
    natural_landscape = phys_w > phys_h
    rot = user_rotation(serial)
    rotated = rot in (ROTATION_90, ROTATION_270)
    is_landscape = natural_landscape != rotated
    orientation = "landscape" if is_landscape else "portrait"
    sw_dp = smallest_width_dp(serial)
    model = _adb(serial, ["shell", "getprop", "ro.product.model"]).strip()
    brand = _adb(serial, ["shell", "getprop", "ro.product.brand"]).strip()
    android = _adb(serial, ["shell", "getprop", "ro.build.version.release"]).strip()
    return {
        "serial": serial,
        "model": model,
        "brand": brand.title() if brand else "",
        "product_name": product_name(model),
        "android": android,
        "orientation": orientation,
        "rotation": rot * 90,
        "smallest_width_dp": sw_dp,
        "auto_rotate": auto_rotate(serial),
        "config_id": f"{orientation}-{rot * 90}-sw{sw_dp}",
    }


def _button_view_flag(serial: str, view_id: str) -> str | None:
    """First character of the FLAGS field for a view in `dumpsys activity top`.

    V=visible, I=invisible, G=gone. Returns None if the view is not in the dump.
    Much faster than a uiautomator dump (~0.2s vs several seconds).

    The view line does not end at the id: newer Android versions append
    ``alpha=… viewInfo = `` before the closing brace, e.g.

        AppCompatImageButton{14fb68b GFED..C.. ......I. 1974,14-2142,182
                             #7f0a00a6 app:id/button_reload alpha=1.0 viewInfo = }

    This used to require ``app:id/<id>}``, which matched on older dumps but returned
    None for *every* view on Android 16 — silently turning the whole reload/stop test
    family into NOTFOUND. Match any non-id character after the id instead, which also
    stops ``button_reload`` from matching a hypothetical ``button_reload_x``.
    """
    out = _adb(serial, ["shell", "dumpsys", "activity", "top"])
    m = re.search(
        r"\{[0-9a-f]+ ([VIG])[A-Z.]* [A-Z.]* \d+,\d+-\d+,\d+ #[0-9a-f]+ app:id/"
        + re.escape(view_id) + r"(?:[\s}])",
        out,
    )
    return m.group(1) if m else None


def reload_button_state(serial: str) -> str:
    """Current state of the toolbar reload/stop button: VISIBLE, INVISIBLE, GONE, NOTFOUND."""
    flag = _button_view_flag(serial, "button_reload")
    if flag is None:
        return "NOTFOUND"
    return {"V": "VISIBLE", "I": "INVISIBLE", "G": "GONE"}[flag]


def reload_button_visible(serial: str) -> bool:
    return reload_button_state(serial) == "VISIBLE"


def reload_button_center(serial: str) -> tuple[int, int] | None:
    """Screen center of the toolbar reload/stop button, for tapping it.

    uiautomator does not expose the button itself, but it sits immediately to the
    left of the tabs button with the same size, so we derive its position from
    tabs_button (which uiautomator does report). Only meaningful while the button
    is visible.
    """
    n = find_node(serial, ":id/tabs_button")
    if not n or not n.bounds:
        return None
    x1, y1, x2, y2 = n.bounds
    w = x2 - x1
    return x1 - w // 2, (y1 + y2) // 2

