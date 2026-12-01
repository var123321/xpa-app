"""Swipe-between-tabs UI test cases, driven through the framework Device API.

Each test is a function taking (device, ctx) and returning None on success or
raising AssertionError with a message on failure. ``device`` is a
:class:`framework.Device` (platform-neutral); tests never touch adb directly.

The pages under swipe report their identity via document.title, which the app
mirrors into the tool bar label (field_text) — same read-back model as the
cursor suite. The action itself is a real touch swipe on the WebView.

    python scripts/tests/run.py --all --group tab-swipe    # every swipe test
    python scripts/tests/run.py --all --test swipe         # by name match
"""
from __future__ import annotations

import atexit
import os
import sys
import threading
import time
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))

ASSETS_DIR = os.path.join(os.path.dirname(__file__), "assets")
PORT = 8893

_server: ThreadingHTTPServer | None = None
_reversed: dict = {}  # device.id -> device, for reverse-tunnel teardown at exit


class _NoCacheHandler(SimpleHTTPRequestHandler):
    """Serve the assets dir, no caching (so ?cb= busting isn't needed)."""

    def __init__(self, *args, **kwargs):
        super().__init__(*args, directory=ASSETS_DIR, **kwargs)

    def send_header(self, key, value):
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
    global _server
    if _server is not None:
        return
    _server = ThreadingHTTPServer(("127.0.0.1", PORT), _NoCacheHandler)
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


def _ensure_reverse(device) -> None:
    """Point the device's localhost:PORT at the host server via an adb reverse tunnel."""
    if device.id not in _reversed:
        device.reverse(PORT)
        _reversed[device.id] = device


def _url(page: str) -> str:
    u = f"http://localhost:{PORT}/{page}"
    return f"{u}?cb={int(time.time() * 1000)}"


def _open(device, page: str) -> None:
    _ensure_server()
    _ensure_reverse(device)
    device.navigate(_url(page))


# --- helpers ---------------------------------------------------------------


def _label(device) -> str:
    time.sleep(0.4)
    status = device.page_status()
    if status:
        return status
    return device.field_text()


def _wait_label(device, contains: str, timeout: float = 20.0) -> None:
    deadline = time.time() + timeout
    label = ""
    while time.time() < deadline:
        label = _label(device)
        if contains in label:
            return
        time.sleep(0.3)
    raise AssertionError(f"label never contained {contains!r}; last label {label!r}")


def _pill_y(device) -> int:
    center = device.field_center()
    if center:
        return center[1]
    _, h = device.screen_size()
    return int(h * 0.94)


def _swipe_left(device) -> None:
    center = device.field_center()
    x = center[0] if center else device.screen_size()[0] // 2
    y = _pill_y(device)
    device.swipe(x + 180, y, x - 180, y, ms=220, wait=1.0)


def _swipe_right(device) -> None:
    center = device.field_center()
    x = center[0] if center else device.screen_size()[0] // 2
    y = _pill_y(device)
    device.swipe(x - 180, y, x + 180, y, ms=220, wait=1.0)


def _two_tabs(device) -> None:
    """Two tabs: Tab A = example.org, Tab B = wikipedia.org."""
    device.settle()
    device.navigate("example.org", reset=True)
    _wait_label(device, "example")
    device.navigate("wikipedia.org", reset=False)
    _wait_label(device, "wikipedia.org")


# --- tests -----------------------------------------------------------------


def test_swipe_left_moves_to_next_tab(device, ctx: dict) -> None:
    """Swipe right to Tab A, then swipe left on the toolbar pill to switch to Tab B."""
    _two_tabs(device)
    _swipe_right(device)
    _wait_label(device, "example")
    _swipe_left(device)
    time.sleep(0.5)
    _wait_label(device, "wikipedia.org")


def test_swipe_right_moves_to_previous_tab(device, ctx: dict) -> None:
    """Swipe right on tab B toolbar pill -> back to tab A."""
    _two_tabs(device)
    _swipe_right(device)
    time.sleep(0.5)
    _wait_label(device, "example")


def test_swipe_at_list_edges_is_noop(device, ctx: dict) -> None:
    """On the first tab, swiping right has no previous tab: stay on A."""
    _two_tabs(device)
    _swipe_right(device)  # B -> A
    _wait_label(device, "example")
    _swipe_right(device)  # already first: no-op
    time.sleep(0.5)
    _wait_label(device, "example")


def test_swipe_down_does_not_switch_tabs(device, ctx: dict) -> None:
    """A vertical fling is not a tab swipe: stay on the same tab."""
    _two_tabs(device)
    w, h = device.screen_size()
    x = w // 2
    device.swipe(x, int(h * 0.75), x, int(h * 0.2), ms=220, wait=1.0)
    time.sleep(0.5)
    _wait_label(device, "wikipedia.org")


ALL_TESTS = [
    test_swipe_left_moves_to_next_tab,
    test_swipe_right_moves_to_previous_tab,
    test_swipe_at_list_edges_is_noop,
    test_swipe_down_does_not_switch_tabs,
]

TEST_DESCRIPTIONS = {
    "test_swipe_left_moves_to_next_tab": "Swiping left on page content switches to the next tab",
    "test_swipe_right_moves_to_previous_tab": "Swiping right switches back to the previous tab",
    "test_swipe_at_list_edges_is_noop": "Swiping right on the first tab does nothing",
    "test_swipe_down_does_not_switch_tabs": "A vertical fling is not a tab swipe",
}

FEATURE_GROUPS = {
    "tab-swipe": ALL_TESTS,
}
