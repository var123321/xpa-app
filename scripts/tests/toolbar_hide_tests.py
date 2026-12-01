"""Tests for the "Hide tool bar after" timeout feature.

The feature (Settings > General > "Hide tool bar after", ``pref_key_hide_tool_bar_timeout``)
auto-hides the tool bar a configurable number of seconds (0-10, 0 = disabled) after a page
has finished loading, and again every time the web view regains input focus. It must:

  * start when the current page transitions from loading to loaded,
  * re-arm when the web view gains input focus (e.g. after editing the address field),
  * NOT be reset by other user interaction,
  * NOT be starved by busy pages that keep firing tab-state callbacks (onPageFinished,
    theme-color reports, late progress>=100 events) - the regression this suite guards,
  * never hide while a page is loading, a menu/panel is open, a video is fullscreen, or
    the address field (or anything but the web view) holds input focus,
  * do nothing when the timeout is 0.

Toolbar visibility is observed over adb through the mirrored address-field text: while the
tool bar is visible the field shows the site name (the label model — domain only — is by
design), and once the tool bar has hidden the field is empty. Page status is read through a
sentinel DOM node rendered by the pages (``Device.page_status()``): the toolbar label shows
the site name by design, so it is no longer a page-status channel. The pages are served from
the host over an ``adb reverse`` tunnel (Fulguris blocks file://). The "busy page" case uses
``assets/theme_flipper.html``, which changes its <meta name="theme-color"> every 2 seconds;
each change is reported through the console and the app treats it as a tab change, so a build
with the bug re-arms the countdown forever and never hides, while a fixed build hides
~timeout s after load.

    python scripts/tests/run.py --all --group toolbar-hide
    python scripts/tests/run.py --device SERIAL --group toolbar-hide
    python scripts/tests/run.py --all --test toolbar
"""
from __future__ import annotations

import atexit
import os
import re
import sys
import threading
import time
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
from framework import keys  # noqa: E402

ASSETS_DIR = os.path.join(os.path.dirname(__file__), "assets")
PORT = 8899

TIMEOUT_KEY = "pref_key_hide_tool_bar_timeout"
FADE_KEY = "pref_key_cursor_fade_timeout"
DEFAULT_VALUE = "0"
DEFAULT_FADE = "3"  # the code default (seconds); 0 = never fade (deterministic overlay checks)

_server: ThreadingHTTPServer | None = None
_reversed: dict = {}  # device.id -> device, for reverse-tunnel teardown at exit

_screen_timeout: dict = {}  # device.id -> original screen_off_timeout, restored in _finish


def _wake(device) -> None:
    """Wake the display and dismiss the keyguard — a dozing screen reads black.

    Over wireless adb the device is not charging, so ``svc power stayon`` does
    not keep the screen on; we extend the screen-off timeout instead (restored
    in _finish).
    """
    old = (device.transport.shell(["shell", "settings", "get", "system", "screen_off_timeout"]) or "").strip()
    _screen_timeout[device.id] = old
    device.transport.shell(["shell", "settings", "put", "system", "screen_off_timeout", "7200000"])
    device.transport.shell(["shell", "input", "keyevent", "224"])  # KEYCODE_WAKEUP
    time.sleep(0.6)
    device.transport.shell(["shell", "wm", "dismiss-keyguard"])
    time.sleep(0.4)


def _focus_app(device, attempts: int = 4) -> None:
    """Make sure the browser owns the screen; other tasks (X, YouTube, ...) can sit in front."""
    for _ in range(attempts):
        if device.foreground_package() == device.package:
            return
        device.launch()
        time.sleep(2.5)
    assert device.foreground_package() == device.package, (
        f"browser never took the foreground (fg: {device.foreground_package()!r})"
    )


class _NoCacheHandler(SimpleHTTPRequestHandler):
    """Serve the assets dir and forbid caching, so each navigation fetches a fresh page."""

    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=ASSETS_DIR, **kwargs)

    def send_header(self, key, value):  # suppress Last-Modified so the client never sends 304
        if key.lower() == "last-modified":
            return
        super().send_header(key, value)

    def end_headers(self):
        self.send_header("Cache-Control", "no-store, must-revalidate")
        self.send_header("Expires", "0")
        super().end_headers()

    def log_message(self, *args):  # keep the test output clean
        pass


def _ensure_server() -> None:
    """Start a host HTTP server serving the assets dir once, in a daemon thread.

    If another suite (e.g. cursor_tests) already bound the port serving the same dir,
    reuse it: the bind raises OSError and we simply carry on.
    """
    global _server
    if _server is not None:
        return
    try:
        _server = ThreadingHTTPServer(("127.0.0.1", PORT), _NoCacheHandler)
    except OSError:
        return
    threading.Thread(target=_server.serve_forever, daemon=True).start()
    atexit.register(_teardown)


def _teardown() -> None:
    for device in list(_reversed.values()):
        try:
            device.reverse_remove(PORT)
        except Exception:  # noqa: BLE001
            pass
    if _server is not None:
        _server.shutdown()


def _url(name: str) -> str:
    return f"http://localhost:{PORT}/{name}?cb={int(time.time()*1000)}"


# The pages are served from localhost, so the tool bar label (site name by
# design) reads exactly this while it is visible.
_PAGE_HOST = urlparse(_url("")).hostname or "localhost"


def _field_host(field: str) -> str:
    """The host part of an address-bar reading.

    The Compose bar labels a page with the host *and keeps a non-default port*
    (``localhost:8899`` for these assets - ``SearchLogic.hostOf``), while the legacy
    bar strips it (``Utils.getDisplayDomainName``). While a page is still loading the
    same field holds the full URL. Compare on the host alone so all three readings
    mean the same thing.
    """
    text = field.strip().lower()
    if "://" in text:
        text = text.split("://", 1)[1]
    text = text.split("/", 1)[0].split("?", 1)[0].split("#", 1)[0]
    return text.rsplit("@", 1)[-1].split(":")[0]


def _is_site_label(field: str) -> bool:
    """True when the bar shows the page's site name, i.e. it is visible and settled.

    A full URL (``http://localhost:8899/page.html``) means the load is still running -
    the label flips to the site name at the load-finished edge these tests time from.
    An empty reading means the tool bar is hidden.
    """
    text = field.strip().lower()
    if "://" in text or "/" in text or "?" in text:
        return False
    return _field_host(text) == _PAGE_HOST


def _set_timeout(device, config_file: str, value: str) -> None:
    """Rewrite the hide-timeout float in the configuration prefs file (app stopped).

    The app reads portrait/landscape configuration prefs from
    ``<pkg>_preferences_<orientation>.xml``. That file only exists once the app has
    written a configuration-specific setting at least once — a fresh install has no
    such file and getSharedPreferences creates it lazily. Bootstrap it here with a
    valid empty map so the timeout entry can be injected on any fresh install.
    """
    device.force_stop()
    path = f"shared_prefs/{device.package}_preferences_{config_file}.xml"
    xml = device.read_prefs(path)
    if "<map" not in xml:
        xml = (
            '<?xml version=\'1.0\' encoding=\'utf-8\' standalone=\'yes\' ?>\n'
            "<map>\n</map>\n"
        )
    entry = f'<float name="{TIMEOUT_KEY}" value="{value}" />'
    pattern = re.compile(rf'<float name="{re.escape(TIMEOUT_KEY)}" value="[^"]*" />')
    xml = pattern.sub(entry, xml) if pattern.search(xml) else xml.replace("</map>", f"    {entry}\n</map>")
    device.write_prefs(path, xml)


def _config_file(device) -> str:
    """The configuration prefs-file suffix is the orientation (portrait/landscape)."""
    return device.config()["orientation"]


# Statuses the pages report before (and after) finishing the load. A navigation
# issued while the session is still restoring a previous tab can be swallowed,
# so _prepare verifies one of these appeared and retries the navigation if not.
_INITIAL_STATUS = {
    "timeout_target.html": {"loading", "loaded"},
    "theme_flipper.html": {"flipper"},
}


def _prepare(device, page: str, value: str) -> float:
    """Stop, set the timeout, open the tunnel, load the page and return t0.

    t0 is the moment the label flips to the page's site name: the load-finished
    edge the hide countdown starts from (the same event the legacy title
    protocol used). It is sampled with the cheap dumpsys-backed field read so
    the measurement is not biased by slow uiautomator dumps. The status node
    only guards against a swallowed navigation (a restored session tab).
    """
    _wake(device)
    _ensure_server()
    _set_timeout(device, _config_file(device), value)
    device.reverse(PORT)
    _reversed[device.id] = device
    device.launch()
    time.sleep(1.0)
    _focus_app(device)
    wanted = _INITIAL_STATUS.get(page)
    for attempt in range(3):
        device.navigate(_url(page), reset=False)
        deadline = time.time() + 12.0
        while time.time() < deadline:
            field = device.field_text().strip().lower()
            if _is_site_label(field):
                t0 = time.time()
                if wanted is None:
                    return t0
                confirm = time.time() + 10.0
                while time.time() < confirm:
                    if (device.page_status() or "").strip().lower() in wanted:
                        return t0
                    time.sleep(0.3)
                break  # wrong page on screen (stale session tab): navigate again
            if field == "" and wanted is not None:
                status = (device.page_status() or "").strip().lower()
                if status in wanted:
                    # The bar already hid before the label could be sampled (short
                    # timeout on a slow wireless link) but this IS the page: return
                    # the observation time - callers asserting an upper bound hold.
                    return time.time()
            time.sleep(0.2)
    raise AssertionError(
        f"page '{page}' never loaded (status: {device.page_status()!r}, field: {device.field_text()!r})"
    )


def _wait_loaded(device, title: str, t0: float, timeout: float = 15.0) -> float:
    """Confirm the page reports the expected status; return t0 unchanged.

    t0 (the label flip / load-finished edge) comes from _prepare(), so nothing
    here contributes to the measured hide delay beyond the status confirmation.
    """
    deadline = time.time() + timeout
    while time.time() < deadline:
        if (device.page_status() or "").strip().lower() == title:
            return t0
        time.sleep(0.3)
    raise AssertionError(
        f"page did not report '{title}' (status: {device.page_status()!r}, field: {device.field_text()!r})"
    )


def _assert_toolbar_reshown(device, timeout: float = 10.0) -> None:
    """The tool bar is visible again: the field shows the page's site name.

    Polled, not a single read: re-showing the bar runs a layout pass, and over a slow
    wireless link one immediate field read can land before the bar has drawn (it reads
    empty, which is indistinguishable from "still hidden").
    """
    deadline = time.time() + timeout
    while time.time() < deadline:
        if _is_site_label(device.field_text()):
            return
        time.sleep(0.4)
    assert False, (
        f"tool bar did not re-appear (field={device.field_text()!r}, expected '{_PAGE_HOST}')"
    )


def _open_search_overlay(device) -> None:
    """Open the full-screen search overlay with the caret in its text field."""
    device.enter_edit()
    assert device.search_overlay_present(), "the search overlay should open when editing starts"


def _close_search_overlay(device) -> None:
    """Dismiss the search overlay, handing the input focus back to the page.

    Back hides the keyboard first and closes the overlay on the second press; loop because
    that two-stage contract is url_field_tests' subject, not this one's.
    """
    for _ in range(4):
        if not device.search_overlay_present():
            return
        device.key(keys.BACK, wait=0.9)
    assert not device.search_overlay_present(), "the search overlay never closed"


def _wait_webview_focused(device, timeout: float = 20.0) -> float:
    """Wait until the web view holds input focus; return the time it was first seen.

    The countdown can only fire while the page has focus, and a focus gain re-arms it, so
    the returned instant (not the load edge) is the honest start of the measured window."""
    deadline = time.time() + timeout
    while time.time() < deadline:
        if device.webview_focused():
            return time.time()
        time.sleep(0.25)
    raise AssertionError("web view never gained input focus after load")


def _wait_toolbar_hidden(device, timeout: float) -> float | None:
    """Absolute timestamp when the toolbar hides (field text goes empty), or None.

    Returns wall-clock time (not a duration) so callers measure against their own
    reference point (the load edge) no matter how many slow reads happened since.
    Empty must be stable (two consecutive reads): a single empty read can be a
    transient parse hiccup, especially while a load is settling.
    """
    start = time.time()
    emptied = None
    while time.time() - start < timeout:
        if device.field_text().strip() == "":
            if emptied is not None:
                return emptied
            emptied = time.time()
        else:
            emptied = None
        time.sleep(0.3)
    return None


def _set_cursor_fade(device, value: str) -> None:
    """Rewrite the cursor fade timeout (app stopped).

    cursorFadeTimeoutMs lives in UserPreferences (@UserPrefs) - the default,
    unsuffixed prefs file - not the orientation-suffixed configuration file.
    """
    device.force_stop()
    path = f"shared_prefs/{device.package}_preferences.xml"
    xml = device.read_prefs(path)
    if "<map" not in xml:
        return  # prefs not initialized yet; the code default applies
    entry = f'<float name="{FADE_KEY}" value="{value}" />'
    # Match a float entry OR a legacy int entry (this pref used to be an int in ms) so a stale
    # value is replaced, never duplicated.
    pattern = re.compile(rf'<(int|float) name="{re.escape(FADE_KEY)}" value="-?\d+" />')
    xml = pattern.sub(entry, xml) if pattern.search(xml) else xml.replace("</map>", f"    {entry}\n</map>")
    device.write_prefs(path, xml)


def _cursor_overlay(device) -> bool:
    """The cursor overlay is present in the hierarchy only while the cursor is on."""
    return device.find_node(":id/cursorOverlay") is not None


def _cursor_toggle(device) -> None:
    """Toggle the cursor via the long-press play/pause hotkey (menu closed)."""
    device.key_longpress(keys.MEDIA_PLAY_PAUSE, wait=1.2)


def _finish(device) -> None:
    """Restore the default timeout so the device is left in a known state."""
    try:
        _set_timeout(device, _config_file(device), DEFAULT_VALUE)
    except Exception as e:  # noqa: BLE001
        print(f"  WARNING: could not reset timeout pref: {e}")
    old = _screen_timeout.pop(device.id, None)
    if old:
        device.transport.shell(["shell", "settings", "put", "system", "screen_off_timeout", old])


def test_toolbar_hides_after_timeout(device, ctx: dict) -> None:
    """With a 10 s timeout the tool bar hides ~10 s after the page has loaded."""
    t0 = _prepare(device, "timeout_target.html", "10")
    try:
        _wait_loaded(device, "loaded", t0)
        hide_ts = _wait_toolbar_hidden(device, 17.0)
        assert hide_ts is not None, "tool bar never hid within 17 s of load"
        hidden = hide_ts - t0
        # Timing is host-side over wireless adb: navigate() and even a single field
        # read can take seconds in slow bursts, so t0 (label flip) and the hide
        # detection each carry seconds of error. The window still catches a bar
        # that never hides, hides far too late, or vanishes almost immediately.
        assert 4.0 <= hidden <= 13.5, f"tool bar hid {hidden:.2f} s after load (expected ~10 s)"
    finally:
        _finish(device)


def test_toolbar_not_starved_on_busy_page(device, ctx: dict) -> None:
    """A busy page that keeps firing tab-state callbacks must not starve the countdown.

    The theme-color flipper re-arms the countdown on every 2 s theme change. Before the
    fix this kept restarting the 5 s countdown forever, so the tool bar never hid; the fix
    arms only on the load->loaded edge, so the tool bar hides ~5 s after load regardless.
    """
    t0 = _prepare(device, "theme_flipper.html", "5")
    try:
        _wait_loaded(device, "flipper", t0)
        # The web view must hold focus for the countdown to fire; the theme-color flips can
        # briefly perturb focus, so wait for it to settle (a fixed build keeps it held, so the
        # countdown armed at load runs to completion). On a buggy build the countdown is
        # re-armed by the spurious tab-state callbacks and never completes.
        focus_ts = _wait_webview_focused(device)
        hide_ts = _wait_toolbar_hidden(device, 16.0)
        assert hide_ts is not None, (
            "tool bar never hid on the busy (theme-color flipping) page - the countdown is "
            "being re-armed by spurious tab-state callbacks"
        )
        # The countdown can only fire while the page holds focus, and a focus gain re-arms it,
        # so a slow link where the web view takes seconds to take focus legitimately pushes the
        # hide later. Allow exactly that measured delay on top of the 13 s window instead of
        # ignoring it - the guard here is the upper bound (starvation), not a lower one.
        focus_delay = max(0.0, focus_ts - t0)
        hidden = hide_ts - t0
        # A single field_text() read can take seconds over wireless adb (measured: 3.5 s in
        # a slow burst), and both t0 and the hide detection pay that latency, so the window
        # is the 5 s timeout plus that error. Starvation is still what this guards: a
        # countdown re-armed by every 2 s theme change never fires at all (the flip interval
        # is shorter than the timeout), and a bar that only hides once the flips stop lands
        # past this bound. The 16 s wait above lets the timing assert report it.
        assert hidden <= 13.0 + focus_delay, (
            f"tool bar took {hidden:.2f} s to hide on the busy page (expected ~5 s; "
            f"focus settled {focus_delay:.2f} s after load)"
        )
    finally:
        _finish(device)


def test_toolbar_not_reset_by_interaction(device, ctx: dict) -> None:
    """A D-pad press after load must not restart the countdown (it stays anchored at load)."""
    t0 = _prepare(device, "timeout_target.html", "10")
    try:
        _wait_loaded(device, "loaded", t0)
        # Press while the bar is certainly still up (a few seconds after the load
        # edge; the 10 s countdown leaves room even on a slow wireless link).
        t_press = time.time()
        device.key(keys.DPAD_CENTER, wait=0.5)
        hide_ts = _wait_toolbar_hidden(device, 17.0)
        assert hide_ts is not None, "tool bar never hid within 17 s of the press"
        from_load = hide_ts - t0
        # Anchored at load (~10 s after), not at the press (~2 s after load, which would
        # read as ~12 s after load under the old interaction-reset semantics). The wide
        # window absorbs host-side sampling error over slow wireless adb (see the hide
        # test above); a reset countdown would read >12 s.
        assert 4.0 <= from_load <= 12.5, (
            f"tool bar hid {from_load:.2f} s after load ({from_load - (t_press - t0):.2f} s after the press); "
            "expected the countdown to stay anchored at load (~10 s after load)"
        )
    finally:
        _finish(device)


def test_toolbar_rearms_on_focus_gain(device, ctx: dict) -> None:
    """After a first auto-hide, regaining web-view focus restarts the countdown."""
    t0 = _prepare(device, "timeout_target.html", "10")
    try:
        _wait_loaded(device, "loaded", t0)
        hide1_ts = _wait_toolbar_hidden(device, 17.0)
        assert hide1_ts is not None, "no first auto-hide to re-arm from"
        # Re-show the tool bar (back, no history navigation / focus change)...
        device.key(keys.BACK, wait=1.5)
        _assert_toolbar_reshown(device)
        # ...take the input focus away from the web view, then give it back: that focus
        # gain re-arms the countdown from scratch (the behavior under test).
        # The current bar is a full-screen search overlay (not the legacy inline field):
        # a tap on "the page" lands on that overlay and the overlay keeps the caret, so the
        # tool bar correctly stays up (the address field has the focus). Back is the
        # documented way out and it hands the input focus back to the page - see
        # url_field_tests.test_back_from_overlay_returns_to_web.
        _open_search_overlay(device)
        _close_search_overlay(device)
        _assert_toolbar_reshown(device)
        t_arm = time.time()
        hide2_ts = _wait_toolbar_hidden(device, 17.0)
        assert hide2_ts is not None, "tool bar never hid again within 17 s of the re-arm"
        hidden2 = hide2_ts - t_arm
        # Lower bound is loose on purpose: t_arm is sampled after the re-show poll, so the
        # real focus gain (which re-arms the countdown) always happens at or before it.
        assert 5.0 <= hidden2 <= 14.0, f"tool bar hid {hidden2:.2f} s after the re-arm (expected ~10 s)"
    finally:
        _finish(device)


def test_toolbar_disabled_at_zero(device, ctx: dict) -> None:
    """A timeout of 0 disables the feature: the tool bar never auto-hides."""
    t0 = _prepare(device, "timeout_target.html", "0")
    try:
        _wait_loaded(device, "loaded", t0)
        time.sleep(6.0)
        _assert_toolbar_reshown(device)
    finally:
        _finish(device)


def test_toolbar_rehides_after_back_reshow(device, ctx: dict) -> None:
    """After an auto-hide, back re-shows the tool bar and it must auto-hide again.

    On a page without in-page history, back hits doBackAction -> showActionBar
    while the web view keeps input focus (back does not move focus). The
    countdown was consumed by the first hide, so only a re-arm at re-show time
    can make the tool bar hide again. Before the fix showActionBar() only
    restored visibility, so the tool bar stayed stuck.
    """
    t0 = _prepare(device, "timeout_target.html", "10")
    try:
        _wait_loaded(device, "loaded", t0)
        hide1_ts = _wait_toolbar_hidden(device, 17.0)
        assert hide1_ts is not None, "no first auto-hide to re-show from"
        device.key(keys.BACK, wait=1.5)
        _assert_toolbar_reshown(device)
        t_reshow = time.time()
        hide2_ts = _wait_toolbar_hidden(device, 17.0)
        assert hide2_ts is not None, (
            "tool bar stayed visible after back re-showed it - the hide countdown was "
            "consumed by the first hide and never re-armed when the tool bar came back"
        )
        hidden2 = hide2_ts - t_reshow
        assert hidden2 <= 13.0, f"tool bar took {hidden2:.2f} s to hide after the re-show (expected ~10 s)"
    finally:
        _finish(device)


def test_cursor_toolbar_rehides_after_back_reshow(device, ctx: dict) -> None:
    """Cursor on the TV: back-reshow after an auto-hide must auto-hide again.

    The cursor overlay is not focusable and the D-pad drives the cursor (not
    focus navigation), so the web view holds input focus the whole time - the
    same conditions as test_toolbar_rehides_after_back_reshow, but with the
    cursor on, which is how the stuck case is hit in the wild.
    """
    if not device.is_leanback():
        ctx["notes"].append("cursor re-hide test skipped (device is not leanback)")
        return
    # Fade disabled so the overlay (and thus the cursor state) is detectable at any
    # moment and the toggle state can be asserted reliably.
    _set_cursor_fade(device, "0")
    t0 = _prepare(device, "timeout_target.html", "10")
    try:
        _wait_loaded(device, "loaded", t0)
        _cursor_toggle(device)
        if not _cursor_overlay(device):
            raise AssertionError("the cursor could not be enabled for the test")
        hide1_ts = _wait_toolbar_hidden(device, 17.0)
        assert hide1_ts is not None, "no first auto-hide with the cursor on"
        device.key(keys.BACK, wait=1.5)
        _assert_toolbar_reshown(device)
        t_reshow = time.time()
        hide2_ts = _wait_toolbar_hidden(device, 17.0)
        assert hide2_ts is not None, (
            "cursor on: tool bar stayed visible after back re-showed it"
        )
        hidden2 = hide2_ts - t_reshow
        assert hidden2 <= 13.0, f"cursor on: tool bar took {hidden2:.2f} s to hide after the re-show"
    finally:
        if _cursor_overlay(device):
            _cursor_toggle(device)
        _set_cursor_fade(device, DEFAULT_FADE)
        _finish(device)


FEATURE_GROUPS = {
    "toolbar-hide": [
        test_toolbar_hides_after_timeout,
        test_toolbar_not_starved_on_busy_page,
        test_toolbar_not_reset_by_interaction,
        test_toolbar_rearms_on_focus_gain,
        test_toolbar_rehides_after_back_reshow,
        test_cursor_toolbar_rehides_after_back_reshow,
        test_toolbar_disabled_at_zero,
    ],
}

ALL_TESTS = [t for group in FEATURE_GROUPS.values() for t in group]

TEST_DESCRIPTIONS = {
    "test_toolbar_hides_after_timeout": (
        "With a 10 s timeout the tool bar auto-hides ~10 s after the page finishes loading"
    ),
    "test_toolbar_not_starved_on_busy_page": (
        "A busy page that keeps firing tab-state callbacks (theme-color changes) does not "
        "starve the countdown - the tool bar still hides ~timeout s after load"
    ),
    "test_toolbar_not_reset_by_interaction": (
        "A D-pad press after load does not reset the countdown (it stays anchored at load)"
    ),
    "test_toolbar_rearms_on_focus_gain": (
        "After a first auto-hide, regaining web-view input focus restarts the countdown"
    ),
    "test_toolbar_rehides_after_back_reshow": (
        "After an auto-hide, back re-shows the tool bar (web view keeps focus) and it "
        "auto-hides again - the countdown is re-armed at re-show"
    ),
    "test_cursor_toolbar_rehides_after_back_reshow": (
        "With the cursor on (TV) the same back-reshow cycle auto-hides again - the "
        "non-focusable cursor overlay must not prevent the re-arm"
    ),
    "test_toolbar_disabled_at_zero": (
        "A timeout of 0 disables the feature (the tool bar never auto-hides)"
    ),
}
