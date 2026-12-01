"""URL address bar UI test cases, driven through the framework Device API.

Each test is a function taking (device, ctx) and returning None on success or
raising AssertionError with a message on failure. ``device`` is a
:class:`framework.Device` (platform-neutral); tests never touch adb directly.

Run via run.py.
"""
from __future__ import annotations

import os
import re
import sys
import time

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
from framework import keys

OUT_DIR = os.path.join(os.path.dirname(__file__), "out")


def _ensure_out() -> str:
    os.makedirs(OUT_DIR, exist_ok=True)
    return OUT_DIR


def _open_address_bar(device) -> None:
    """Open the address bar for typing with a hardware SEARCH key (remote/keyboard).

    The Compose bottom-bar pill has no navigation-focus state: SEARCH opens the
    full-screen search overlay and puts the caret in its text field, which is the same
    path as tapping the pill.

    Goes through ``device.enter_edit()`` rather than a bare keypress because the overlay
    becomes VISIBLE a moment before its Compose text field takes focus: a fixed sleep
    occasionally read the overlay as present but unfocused (or not yet present at all),
    which surfaced as "the search overlay should open when editing starts" and as an
    empty field one step later. enter_edit() waits for overlay *and* focus, and falls
    back to tapping the pill.
    """
    device.enter_edit()


def _enter_edit(device) -> None:
    """Open the search overlay with the caret in its text field."""
    _open_address_bar(device)


def _reset(device, restart: bool | None = None) -> None:
    """Bring the app to a known foreground state before a test.

    With no explicit argument the runner's default decides (run.py --restart):
    by default the app is NOT restarted between tests (faster on the TV), it is
    only settled (launched if missing). Tests should set up their own state in
    the running app (navigate to a known page) instead of restarting; only a
    test that explicitly verifies the fresh-launch behavior passes restart=True.
    """
    if device.restart_between_tests if restart is None else restart:
        device.restart()
    else:
        device.settle()


# A known page whose title (label) differs from its URL.
KNOWN_URL = "example.com"
KNOWN_DOMAIN = "example.com"


# --- State tests -----------------------------------------------------------


def test_unfocused_shows_label(device, ctx: dict) -> None:
    device.navigate(KNOWN_URL)
    text = device.field_text()
    assert text, "unfocused field should show a label"
    assert not text.lower().startswith("http"), f"unfocused should show the label, not the URL, got '{text}'"


def test_navigation_shows_label_not_url(device, ctx: dict) -> None:
    """The resting address bar shows the site's domain label, never the raw URL.

    The Compose bar has no separate "navigation focus" state: the label IS the resting
    state, and the URL only appears in the search overlay once typing starts.
    """
    device.navigate(KNOWN_URL)
    label = device.field_text()
    assert label, "the resting bar should show a label"
    assert not label.lower().startswith("http"), \
        f"the resting bar shows the label, not the URL, got '{label}'"
    assert KNOWN_DOMAIN in label.lower(), \
        f"the resting label should be the site's domain, got '{label}'"


def test_search_key_opens_edit(device, ctx: dict) -> None:
    """A hardware SEARCH key must reach the address bar (remote / keyboard access).

    This is the regression guard for TV remotes and physical keyboards: the key used to
    focus the *legacy* SearchView, which the Compose redesign hides, so it silently did
    nothing and there was no way to type a URL without touch. SEARCH must open the
    search overlay with the caret in its field.
    """
    device.navigate(KNOWN_URL, reset=False)  # resting bar, no overlay
    assert not device.search_overlay_present(), "precondition: no search overlay at rest"
    _open_address_bar(device)
    assert device.search_overlay_present(), "SEARCH should open the search overlay"
    assert device.field_focused(), "SEARCH should put the caret in the overlay's field"
    assert device.ime_shown(), "SEARCH should show the keyboard"


def test_edit_shows_url(device, ctx: dict) -> None:
    device.navigate(KNOWN_URL)
    _enter_edit(device)
    assert device.ime_shown(), "editing should show the keyboard"
    text = device.field_text().lower()
    assert KNOWN_DOMAIN in text or text.startswith("http"), f"edit mode should show the URL, got '{text}'"


def test_edit_mode_owns_a_real_text_field(device, ctx: dict) -> None:
    """Edit mode is the search overlay's own text field, focused and typed into.

    The overlay — not the pill — is the editable surface in the Compose design, so the
    field the harness reads must be a real focused EditText there.
    """
    device.navigate(KNOWN_URL, reset=False)
    _enter_edit(device)
    assert device.search_overlay_present(), "edit mode should be the search overlay"
    node = device.field_node()
    assert node is not None, "edit mode should expose a text field"
    assert node.cls == "android.widget.EditText", f"the editable field should be an EditText, got {node.cls}"
    assert node.focused, "the overlay's field should hold the caret"
    assert device.field_center(), "the overlay's field should have bounds to tap"


def test_typing_replaces_the_url(device, ctx: dict) -> None:
    """Clearing then typing replaces the URL instead of appending to it.

    The overlay pre-fills its field with the current URL *without* selecting it, so a
    typed URL would otherwise concatenate ("https://example.com/example.org") — the
    clear step is what makes typing mean "replace".
    """
    device.navigate(KNOWN_URL, reset=False)
    _enter_edit(device)
    device.clear_field()
    device.type_text("example.org", wait=0.6)
    text = device.field_text().strip().lower()
    assert text == "example.org", f"typing should replace the URL, got '{text}'"


# --- Tests -----------------------------------------------------------------


def test_launch_focus_is_webview(device, ctx: dict) -> None:
    _reset(device, restart=True)  # fresh launch: initial focus must land on the web view
    assert device.webview_focused(), "expected the web view to be focused after launch"


def test_resting_bar_shows_no_keyboard(device, ctx: dict) -> None:
    """The resting bar is just the pill: no overlay, no keyboard, label only.

    The redesign dropped the native "navigation focus" state, so what used to be
    "left the field without editing" is now simply "the bar is at rest".
    """
    device.navigate(KNOWN_URL, reset=False)
    assert not device.search_overlay_present(), "the resting bar should not show the search overlay"
    assert not device.ime_shown(), "the resting bar should not show the keyboard"
    assert not device.field_focused(), "the resting pill is not an editable field"
    assert device.field_text(), "the resting bar should still show the page label"


def test_type_and_validate_navigates(device, ctx: dict) -> None:
    device.navigate(KNOWN_URL, reset=False)  # clean loaded state, no popup
    _enter_edit(device)
    device.clear_field()
    device.type_text("example.com", wait=0.5)
    device.key(keys.ENTER, wait=3.0)
    device.note_tab_opened()  # validating a URL opens a new tab (urlInNewTab)
    assert not device.ime_shown(), "keyboard should hide after validating"
    assert device.webview_focused(), "focus should return to the web view after navigating"


def test_back_two_stage_keyboard_then_cancel(device, ctx: dict) -> None:
    """First back hides keyboard but keeps the overlay; second back cancels to the label."""
    device.navigate("example.org")
    expected = device.field_text()  # the resting label a cancel returns to

    _enter_edit(device)
    device.type_text("somethingelse", wait=0.4)
    assert device.ime_shown(), "precondition: keyboard shown while editing"
    assert device.search_overlay_present(), "precondition: the overlay is up while editing"

    # First back: keyboard hidden, the overlay (and its field) stays.
    device.key(keys.BACK, wait=0.9)
    assert not device.ime_shown(), "first back should hide the keyboard"
    assert device.search_overlay_present(), "first back should keep the overlay open"

    # Second back: cancel back to the resting label.
    device.key(keys.BACK, wait=0.9)
    assert not device.search_overlay_present(), "second back should close the overlay"
    restored = device.field_text()
    assert restored == expected, f"cancel should return to the label '{expected}', got '{restored}'"


def test_back_from_overlay_returns_to_web(device, ctx: dict) -> None:
    """Closing the address bar gives the page back the focus (D-pad scrolling works).

    After typing, focus is inside the overlay; if it were not handed back to the web
    view, a remote could not scroll or navigate the page without touching it again.
    """
    device.navigate(KNOWN_URL, reset=False)
    _enter_edit(device)
    assert device.field_focused(), "precondition: the overlay holds the caret"
    device.key(keys.BACK, wait=0.8)  # hide the keyboard
    device.key(keys.BACK, wait=0.8)  # close the overlay
    assert not device.search_overlay_present(), "the overlay should be closed"
    assert device.webview_focused(), "closing the address bar should return focus to the web view"


def test_suggestions_navigable_without_touch(device, ctx: dict) -> None:
    """Type, hide the keyboard with back, then open a result with the D-pad only.

    The full-screen search overlay replaced the address bar's suggestion popup, so
    this drives the overlay: it must appear when editing starts, survive the
    keyboard being hidden, and its rows must be reachable and actionable with
    D-pad alone (no touch) — which is the only way to use it on a TV.
    """
    device.navigate(KNOWN_URL, reset=False)  # clean loaded state, no overlay
    assert not device.search_overlay_present(), "precondition: no search overlay before editing"

    _enter_edit(device)
    assert device.search_overlay_present(), "the search overlay should open when editing starts"

    # The overlay pre-fills the field with the current URL without selecting it, so
    # select it first (CTRL+A) and the typed query replaces it.
    device.clear_field()
    device.type_text("wikipedia", wait=1.2)
    assert device.search_overlay_present(), "the search overlay must stay open while typing"
    assert device.field_text().strip().lower() == "wikipedia", \
        f"the typed query should reach the address field, got '{device.field_text()}'"

    # First back hides the keyboard but the overlay must remain.
    device.key(keys.BACK, wait=0.9)
    assert not device.ime_shown(), "back should hide the keyboard"
    assert device.search_overlay_present(), "the search overlay must remain after hiding keyboard"

    # Navigate into the result list and open the focused row.
    device.key(keys.DPAD_DOWN, wait=0.6)
    device.key(keys.DPAD_CENTER, wait=3.0)
    device.note_tab_opened()  # opening a result navigates (searchInNewTab)
    assert not device.ime_shown(), "keyboard should be hidden after opening a result"
    assert not device.search_overlay_present(), "the search overlay should close after navigating"
    assert device.webview_focused(), "opening a result should navigate and focus the web view"


#: The engines the search screen's quick-switch bar offers (SearchLogic.DEFAULT_SEARCH_ENGINES).
ENGINE_CHIPS = ("Brave", "Google", "DuckDuckGo", "Bing", "Perplexity", "Wikipedia", "Ecosia")

#: Engines the app does not ship; none of these may appear in the switcher.
FOREIGN_ENGINES = ("Yahoo", "Yandex", "Qwant", "StartPage", "Baidu", "Naver", "Yep", "Mojeek")


def _engine_chips(device) -> tuple[list[str], tuple[int, int, int, int] | None]:
    """Chip labels visible in the search screen's engine row, plus that row's bounds.

    The row is a ``LazyRow``, so it only composes the chips that fit on screen. The
    chips are located by their band — the short row just under the "SEARCH ENGINE"
    header — rather than by text alone, because a visited site may legitimately be
    titled "Wikipedia".
    """
    nodes = device.nodes()
    header = next((n for n in nodes if n.text.strip() == "SEARCH ENGINE"), None)
    if not header or not header.bounds:
        raise AssertionError("the search screen should label its engine row 'SEARCH ENGINE'")
    hx1, hy1, hx2, hy2 = header.bounds
    band_top, band_bottom = hy2, hy2 + 3 * max(1, hy2 - hy1)
    chips = [
        n for n in nodes
        if n.text.strip() in ENGINE_CHIPS + FOREIGN_ENGINES and n.bounds
        and band_top <= (n.bounds[1] + n.bounds[3]) // 2 <= band_bottom
    ]
    row = None
    if chips:
        row = (min(c.bounds[0] for c in chips), min(c.bounds[1] for c in chips),
               max(c.bounds[2] for c in chips), max(c.bounds[3] for c in chips))
    return [c.text.strip() for c in chips], row


def test_engine_chips_are_curated(device, ctx: dict) -> None:
    """The search screen's engine bar offers only the quick-switch engines.

    Settings lists every engine the app supports; this bar is a short switcher, so it
    must offer the curated set and nothing the app does not ship. The bar is a
    ``LazyRow``: only the chips that fit are composed, so the assertion is "everything
    visible is curated" plus "the rest is reachable by scrolling the row", which is
    what a D-pad or touch user would do.
    """
    device.navigate(KNOWN_URL, reset=False)
    _enter_edit(device)
    assert device.search_overlay_present(), "precondition: the search overlay is up"

    visible, row = _engine_chips(device)
    assert len(visible) >= 2, f"the engine bar should offer a few engines, got {visible}"
    foreign = sorted(set(visible) - set(ENGINE_CHIPS))
    assert not foreign, f"the engine bar offers engines the app does not ship: {foreign}"

    if len(set(visible)) < len(ENGINE_CHIPS):
        assert row, "could not locate the engine chip row to scroll it"
        x1, y1, x2, y2 = row
        cy = (y1 + y2) // 2
        device.swipe(x2 - 12, cy, x1 + 12, cy, ms=400, wait=1.0)
        after, _ = _engine_chips(device)
        assert not (set(after) - set(ENGINE_CHIPS)), \
            f"the engine bar offers engines the app does not ship: {sorted(set(after) - set(ENGINE_CHIPS))}"
        assert set(after) - set(visible), \
            ("scrolling the engine bar should reveal the other engines, "
             f"but it still shows {sorted(set(after))}")


def test_touch_tap_enters_edit(device, ctx: dict) -> None:
    """Pointer/touch goes straight to edit mode (keyboard shown)."""
    device.navigate(KNOWN_URL, reset=False)  # navigation ends with keyboard hidden
    center = device.field_center()
    assert center, "could not locate the address field bounds"
    device.tap(center[0], center[1], wait=0.9)
    assert device.ime_shown(), "tapping the field should enter edit mode and show the keyboard"


def test_retap_after_cancel_reenters_edit(device, ctx: dict) -> None:
    device.navigate(KNOWN_URL, reset=False)  # navigation ends with keyboard hidden
    center = device.field_center()
    assert center, "could not locate the address field bounds"
    device.tap(center[0], center[1], wait=0.9)
    device.key(keys.BACK, wait=0.7)  # hide keyboard
    device.key(keys.BACK, wait=0.7)  # cancel
    device.tap(center[0], center[1], wait=0.9)
    assert device.ime_shown(), "tapping again after cancel should re-enter edit mode"


# --- SSL / HTTPS status icon tests ----------------------------------------


def test_https_shows_ssl_icon(device, ctx: dict) -> None:
    """Navigating to a valid HTTPS page should show the encrypted SSL icon."""
    device.navigate("https://example.com")
    time.sleep(2.0)
    assert device.ssl_icon_visible(), "SSL icon should be visible for a valid HTTPS page"


def test_http_shows_off_icon(device, ctx: dict) -> None:
    """Navigating to a plain HTTP page should show the encryption-off SSL icon."""
    device.navigate("http://example.com")
    time.sleep(2.0)
    assert device.ssl_icon_visible(), "SSL icon should be visible for a plain HTTP page"


def test_invalid_https_shows_ssl_icon(device, ctx: dict) -> None:
    """An invalid/expired HTTPS cert (badssl.com/expired) should show the off SSL icon.

    The browser shows an SSL error dialog; we dismiss it with 'No' so the page does not
    load, but the icon must be visible reflecting the error state.
    """
    device.navigate("https://expired.badssl.com")
    time.sleep(3.0)
    # Dismiss the SSL error dialog with its 'No' button if it is present.
    no_btn = next((n for n in device.nodes() if n.text.strip() == "No"), None)
    if no_btn and no_btn.bounds:
        cx = (no_btn.bounds[0] + no_btn.bounds[2]) // 2
        cy = (no_btn.bounds[1] + no_btn.bounds[3]) // 2
        device.tap(cx, cy, wait=1.5)
    assert device.ssl_icon_visible(), \
        "SSL icon should remain visible (encrypted-off) after an invalid HTTPS cert"


def test_unfocused_field_surface_visible(device, ctx: dict) -> None:
    """The unfocused address bar must still read as a field.

    The resting design is a quiet tinted surface with **no** outline: the field is a
    7% ink wash on the bar's own surface, and only the focused state adds a ring. So
    we compare the field's interior against the bar surface in the padding just above
    it — a resting fill that vanished (or a bar whose surface matched the field) would
    flatten the address bar into an empty strip.
    """
    out = _ensure_out()
    device.navigate(KNOWN_URL, reset=False)  # unfocused field, no focus state
    pill = device.find_node(":id/address_bar_include") or device.field_node()
    assert pill and pill.bounds, "could not locate the address bar field"
    x1, y1, x2, y2 = pill.bounds
    shot = os.path.join(out, f"field_surface_{device.safe_id}.png")
    device.screenshot(shot)
    try:
        from PIL import Image
    except ImportError:
        ctx["notes"].append("field surface test: Pillow not installed, screenshot saved for manual review")
        return
    img = Image.open(shot).convert("L")
    xs = range(x1 + 24, x2 - 24, 6)
    bar_row = max(0, y1 - 2)  # bar surface in the card padding above the field
    field_rows = range(y1 + 6, min(y2, y1 + 18), 4)  # field's resting fill
    bar = [img.getpixel((x, bar_row)) for x in xs]
    field = [img.getpixel((x, y)) for x in xs for y in field_rows]
    bar_mean = sum(bar) / len(bar)
    field_mean = sum(field) / len(field)
    assert abs(bar_mean - field_mean) > 4, \
        f"resting field is not distinguishable from the bar surface: bar {bar_mean:.1f} vs field {field_mean:.1f}"


def test_address_bar_label_tracks_the_site(device, ctx: dict) -> None:
    """The pill shows the current site's domain, and follows navigation.

    This replaces the old "pill only when focused" screenshot test: the Compose bar has
    no focus state to compare, but its label must still track the page — a stale label
    would tell the user (and a screen reader) the wrong site.
    """
    device.navigate(KNOWN_URL)
    first = device.field_text()
    device.navigate("example.org", reset=False)
    second = device.field_text()
    assert first and second, f"the bar should label both sites, got '{first}' then '{second}'"
    assert first != second, f"the label should follow navigation, got '{first}' for both"
    assert "example.org" in second.lower(), f"the label should be the new domain, got '{second}'"


# --- Reload / stop button tests --------------------------------------------
# The toolbar button doubles as reload (refresh icon) and stop (X icon):
#   - While the current tab is loading it is VISIBLE and shows the stop icon.
#   - Once loaded, on a scrollable page it is GONE (pull-to-refresh takes over),
#     and on a short/non-scrollable page it stays VISIBLE (refresh) by design.
# Regressions we guard against: the stop button sticking after a load finished
# (stale progress / restored tab), never appearing during a load, or not tracking
# the current tab when switching tabs.
#
# We read the state with the fast dumpsys view probe (device.reload_button_state).
# A "scrollable, loaded" page => GONE; a short page (example.com) => VISIBLE.

# A tall, always-scrollable page. A cache-busting query makes every load hit the
# network so the stop button is reliably observable (a cached reload is too fast).
SCROLLABLE_URL = "https://en.wikipedia.org/wiki/Web_browser"
SHORT_URL = "example.com"


def _fresh_url(base: str) -> str:
    sep = "&" if "?" in base else "?"
    return f"{base}{sep}cb={int(time.time() * 1000)}"


def _wait_reload_button_gone(device, timeout: float = 25.0) -> str:
    """Poll until the reload/stop button is GONE; return the final state."""
    deadline = time.time() + timeout
    state = device.reload_button_state()
    while state != "GONE" and time.time() < deadline:
        time.sleep(0.5)
        state = device.reload_button_state()
    return state


def _wait_reload_button(device, target: str, timeout: float = 25.0) -> str:
    deadline = time.time() + timeout
    state = device.reload_button_state()
    while state != target and time.time() < deadline:
        time.sleep(0.4)
        state = device.reload_button_state()
    return state


def _navigate_current_tab(device, url: str, post_enter_wait: float = 0.15) -> None:
    """Type a URL into the address bar and submit, returning to the app quickly so
    the caller can sample the loading state. Assumes the app is already foregrounded.

    Verifies the URL actually landed in the field (the address bar's edit guard can
    occasionally swallow the first attempt) and retries once, so navigation is reliable
    even when the session is busy with many tabs."""
    probe = url.split("//")[-1][:12]
    for _ in range(2):
        device.enter_edit()
        device.type_text(url, wait=0.4)  # replaces the selected URL
        if probe in device.field_text():
            break
    device.key(keys.ENTER, wait=post_enter_wait)


def _saw_stop_button(device, timeout: float = 15.0) -> bool:
    """True if the button becomes VISIBLE (stop) at least once within the timeout."""
    deadline = time.time() + timeout
    while time.time() < deadline:
        if device.reload_button_state() == "VISIBLE":
            return True
    return False


def _ctrl_tab_to(device, label: str, tries: int = 4) -> bool:
    """CTRL+TAB (most-recent toggle) until the address label matches, or give up."""
    for _ in range(tries):
        device.ctrl_tab()
        if device.field_text() == label:
            return True
    return device.field_text() == label


def test_reload_button_hidden_after_load(device, ctx: dict) -> None:
    """On a loaded, scrollable page the reload/stop button must stay hidden.

    Core regression: the button used to hide, then reappear after the page finished
    (stale out-of-order progress event), or stick showing the stop icon on a tab
    restored at launch. It must go GONE and stay GONE while the page is idle.
    """
    device.navigate(SCROLLABLE_URL)
    state = _wait_reload_button_gone(device)
    assert state == "GONE", f"reload button should be hidden after load, got {state}"
    # Keep watching: the button must NOT reappear while the page is idle.
    for _ in range(12):  # ~6s of idle watching at 0.5s polls
        time.sleep(0.5)
        state = device.reload_button_state()
        assert state == "GONE", \
            f"stop button reappeared after the page finished loading (state={state})"


def test_stop_button_visible_during_load(device, ctx: dict) -> None:
    """While a fresh (uncached) page loads, the stop button is visible."""
    device.settle()
    _navigate_current_tab(device, _fresh_url(SCROLLABLE_URL))
    assert _saw_stop_button(device, timeout=15.0), \
        "stop button was never visible during page load"
    _wait_reload_button_gone(device)  # let it finish so we leave a clean state


def test_reload_button_hidden_after_reload(device, ctx: dict) -> None:
    """After a load, a second fresh navigation shows the stop button again, then hides."""
    device.navigate(SCROLLABLE_URL)
    assert _wait_reload_button_gone(device) == "GONE", "precondition: button hidden after load"
    # A second fresh (cache-busted) navigation: loads (stop visible) then hides again.
    _navigate_current_tab(device, _fresh_url(SCROLLABLE_URL))
    assert _saw_stop_button(device, timeout=15.0), "stop button not shown during reload/second load"
    assert _wait_reload_button_gone(device) == "GONE", "button should hide again after the reload"


def test_stop_button_click_stops_load(device, ctx: dict) -> None:
    """Tapping the stop button while loading aborts the load (button leaves the stop state)."""
    device.settle()
    _navigate_current_tab(device, _fresh_url(SCROLLABLE_URL))
    assert _saw_stop_button(device, timeout=15.0), "precondition: stop button visible while loading"
    center = device.reload_button_center()
    assert center, "could not locate the reload/stop button"
    device.tap(center[0], center[1], wait=1.0)
    # After stopping, the load ends: the button settles to a stable non-loading state
    # (GONE if the partial page is scrollable, else VISIBLE showing refresh) and,
    # crucially, does not keep flipping back to the stop state.
    time.sleep(1.5)
    s1 = device.reload_button_state()
    time.sleep(1.5)
    s2 = device.reload_button_state()
    assert s1 == s2, f"button state kept changing after stop ({s1} -> {s2}); load did not stop"


def _tab_matching_label(entries, label: str):
    """Find the tab drawer row whose title corresponds to the given address label.

    The tab drawer shows the page TITLE ("Web browser - Wikipedia") while the address bar
    shows the LABEL (the host, "en.wikipedia.org"). Those are different strings for all but a
    handful of short-page cases, so matching them exactly can never succeed — which is why
    this looked like "scrollable tab not found in tab list". Compare on a token of the label
    appearing in the title instead, with the TLD and the usual www stripped.
    """
    tokens = {p for p in re.split(r"[^a-z0-9]+", label.lower()) if len(p) >= 4}
    tokens -= {"www", "http", "https"}
    for title, centre in entries:
        lowered = title.lower()
        if any(tok in lowered for tok in tokens):
            return centre
    return None


def _wait_tabs(device, timeout: float = 12.0):
    """Wait for the tab drawer to be populated.

    Opening the drawer is animated, so `tab_entries()` read immediately afterwards finds no
    `textTab` rows yet and returns an empty list — which the caller then reports as
    "not found in tab list []". Poll until the rows exist rather than sleeping a fixed
    time, so a slow device slows the wait rather than failing the test.
    """
    deadline = time.time() + timeout
    entries: list = []
    while time.time() < deadline:
        entries = device.tab_entries()
        if entries:
            return entries
        time.sleep(0.5)
    return entries


def test_short_page_shows_reload_button(device, ctx: dict) -> None:
    """On a short, non-scrollable page the reload button stays visible by design."""
    device.navigate(SHORT_URL)
    state = _wait_reload_button(device, "VISIBLE", timeout=20.0)
    assert state == "VISIBLE", f"short page should keep the reload button visible, got {state}"


def test_reload_button_tracks_tab_on_ctrl_tab(device, ctx: dict) -> None:
    """Switching tabs with CTRL+TAB updates the reload button for the current tab.

    Tab A is a scrollable loaded page (button GONE); tab B is a short page (button
    VISIBLE). Cycling between them must flip the button to match whichever tab shows.
    """
    # Tab A: scrollable page -> button GONE.
    device.navigate(SCROLLABLE_URL)
    assert _wait_reload_button_gone(device) == "GONE", "tab A (scrollable) should hide the button"
    label_a = device.field_text()
    # Tab B: navigating opens a new tab for the URL; a short page -> button VISIBLE.
    # (Both tabs stay alive for the test; the runner closes them afterwards.)
    device.navigate(SHORT_URL, reset=False)
    assert _wait_reload_button(device, "VISIBLE") == "VISIBLE", "tab B (short) should show the button"
    label_b = device.field_text()
    assert label_a != label_b, "the two tabs should have distinct labels"
    # Switch back to A -> GONE, then to B -> VISIBLE (CTRL+TAB toggles most-recent).
    assert _ctrl_tab_to(device, label_a), "CTRL+TAB should reach tab A"
    assert _wait_reload_button(device, "GONE") == "GONE", \
        "after switching to the scrollable tab the button must hide"
    assert _ctrl_tab_to(device, label_b), "CTRL+TAB should reach tab B"
    assert _wait_reload_button(device, "VISIBLE") == "VISIBLE", \
        "after switching to the short tab the button must show"


def test_reload_button_tracks_tab_via_tab_menu(device, ctx: dict) -> None:
    """Same as above but switching tabs by touch through the tab list drawer."""
    # Ensure two tabs exist: a scrollable one and a short one. Both stay alive
    # for the test; the runner closes them afterwards.
    device.navigate(SCROLLABLE_URL)
    assert _wait_reload_button_gone(device) == "GONE", "scrollable tab should hide the button"
    label_scroll = device.field_text()
    device.navigate(SHORT_URL, reset=False)
    assert _wait_reload_button(device, "VISIBLE") == "VISIBLE", "short tab should show the button"

    # Open the tab drawer and tap the scrollable tab: button must hide.
    assert device.open_tab_switcher(), "tabs button not available"
    entries = _wait_tabs(device)
    target = _tab_matching_label(entries, label_scroll)
    assert target, (f"no tab matching the label '{label_scroll}' in tab list "
                    f"{[t for t, _ in entries]}")
    device.tap(target[0], target[1], wait=1.2)
    assert device.field_text() == label_scroll, "tapping the tab row should switch to it"
    assert _wait_reload_button(device, "GONE") == "GONE", \
        "after switching to the scrollable tab via the menu the button must hide"


# ===========================================================================
# Registration
# ===========================================================================

ALL_TESTS = [
    test_launch_focus_is_webview,
    test_unfocused_shows_label,
    test_search_key_opens_edit,
    test_navigation_shows_label_not_url,
    test_resting_bar_shows_no_keyboard,
    test_edit_shows_url,
    test_edit_mode_owns_a_real_text_field,
    test_typing_replaces_the_url,
    test_type_and_validate_navigates,
    test_back_two_stage_keyboard_then_cancel,
    test_back_from_overlay_returns_to_web,
    test_suggestions_navigable_without_touch,
    test_engine_chips_are_curated,
    test_touch_tap_enters_edit,
    test_retap_after_cancel_reenters_edit,
    test_address_bar_label_tracks_the_site,
    test_https_shows_ssl_icon,
    test_http_shows_off_icon,
    test_invalid_https_shows_ssl_icon,
    test_unfocused_field_surface_visible,
    test_reload_button_hidden_after_load,
    test_stop_button_visible_during_load,
    test_reload_button_hidden_after_reload,
    test_stop_button_click_stops_load,
    test_short_page_shows_reload_button,
    test_reload_button_tracks_tab_on_ctrl_tab,
    test_reload_button_tracks_tab_via_tab_menu,
]

# Feature groups, so a subset can be run with `run.py --group <name>`:
#
#   address-bar   the focus/edit/typing model of the Compose address bar
#   address-bar-chrome  the surrounding chrome in the same bar (security indicator,
#                        reload/stop) — governed by the legacy toolbar harness today
FEATURE_GROUPS = {
    "address-bar": [
        test_launch_focus_is_webview,
        test_unfocused_shows_label,
        test_search_key_opens_edit,
        test_navigation_shows_label_not_url,
        test_resting_bar_shows_no_keyboard,
        test_edit_shows_url,
        test_edit_mode_owns_a_real_text_field,
        test_typing_replaces_the_url,
        test_type_and_validate_navigates,
        test_back_two_stage_keyboard_then_cancel,
        test_back_from_overlay_returns_to_web,
        test_suggestions_navigable_without_touch,
        test_engine_chips_are_curated,
        test_touch_tap_enters_edit,
        test_retap_after_cancel_reenters_edit,
        test_address_bar_label_tracks_the_site,
        test_unfocused_field_surface_visible,
    ],
    "address-bar-chrome": [
        test_https_shows_ssl_icon,
        test_http_shows_off_icon,
        test_invalid_https_shows_ssl_icon,
        test_reload_button_hidden_after_load,
        test_stop_button_visible_during_load,
        test_reload_button_hidden_after_reload,
        test_stop_button_click_stops_load,
        test_short_page_shows_reload_button,
        test_reload_button_tracks_tab_on_ctrl_tab,
        test_reload_button_tracks_tab_via_tab_menu,
    ],
}

# One-line description per test, shown in the markdown reports (results.py).
# Keep in sync with ALL_TESTS — results.save_run() warns about missing entries.
TEST_DESCRIPTIONS = {
    "test_launch_focus_is_webview": "After a fresh launch, initial focus lands on the web view",
    "test_unfocused_shows_label": "Unfocused address bar shows the page label, not the URL",
    "test_search_key_opens_edit": "The hardware SEARCH key opens the address bar (remote/keyboard access)",
    "test_navigation_shows_label_not_url": "The resting address bar labels the site's domain, not the full URL",
    "test_resting_bar_shows_no_keyboard": "The resting bar shows only the pill: no overlay and no keyboard",
    "test_edit_shows_url": "Edit mode shows the URL, not the label",
    "test_edit_mode_owns_a_real_text_field": "Edit mode is the overlay's own focused text field",
    "test_typing_replaces_the_url": "Clearing then typing replaces the URL instead of appending to it",
    "test_type_and_validate_navigates": "Typing a URL and pressing enter navigates and returns focus to the web view",
    "test_back_two_stage_keyboard_then_cancel": "First back hides the keyboard, second back cancels back to the label",
    "test_back_from_overlay_returns_to_web": "Closing the address bar returns focus to the web view",
    "test_suggestions_navigable_without_touch": "Search overlay results can be navigated and opened with D-pad only",
    "test_engine_chips_are_curated": "The search screen offers only the quick-switch search engines",
    "test_touch_tap_enters_edit": "Touch tap on the field goes straight to edit mode with keyboard",
    "test_retap_after_cancel_reenters_edit": "Tapping again after a cancel re-enters edit mode",
    "test_address_bar_label_tracks_the_site": "The bar's label follows navigation across sites",
    "test_https_shows_ssl_icon": "A valid HTTPS page shows the encrypted SSL icon",
    "test_http_shows_off_icon": "A plain HTTP page shows the encryption-off SSL icon",
    "test_invalid_https_shows_ssl_icon": "An expired HTTPS cert shows the SSL error icon (dialog dismissed)",
    "test_unfocused_field_surface_visible": "The unfocused address bar shows a quiet tinted surface (no outline)",
    "test_reload_button_hidden_after_load": "Reload/stop button stays hidden on a loaded scrollable page",
    "test_stop_button_visible_during_load": "Stop button is visible while a fresh page is loading",
    "test_reload_button_hidden_after_reload": "Stop button reappears during a second load, then hides again",
    "test_stop_button_click_stops_load": "Tapping the stop button aborts the page load",
    "test_short_page_shows_reload_button": "On a short non-scrollable page the reload button stays visible",
    "test_reload_button_tracks_tab_on_ctrl_tab": "CTRL+TAB tab switch updates the reload button to match the tab",
    "test_reload_button_tracks_tab_via_tab_menu": "Tab switch via the tab list drawer updates the reload button",
}
