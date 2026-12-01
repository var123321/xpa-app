"""Tests for "Customise Home" — the home-screen presentation sheet and Favorites.

The feature has two halves that must not blur:

  * **Customise Home** (the gear in the header) edits *presentation*: cards per row,
    labels, tile shape, which blocks are visible, and the order of the groups. It lives
    in its own prefs file (``apex_home_prefs``) so "Reset layout" can never delete a
    group, a site or a favorite.
  * **Manage Library → Favorites** (and the tile long-press menu) picks *which* sites are
    pinned. Nothing renders on the home screen while the list is empty — no empty row,
    no "Favorites 0" placeholder.

Two readback channels, chosen for cost:

  * **The settings blob itself** (``apex_home_prefs.xml``, read with ``run-as cat``) — a
    few milliseconds, and the authoritative record of what was stored. Every "the control
    did something, and it persisted" assertion uses it.
  * **The accessibility tree** — ~20 s per dump on a wireless MIUI phone, so each test
    takes an explicit snapshot and reuses it for every lookup and tap, and only dumps
    again at a state change that must be *seen* (sheet open, grid re-flowed, Favorites
    row appeared). Tiles in one grid row share a top edge, which is how "cards per row"
    is verified as real layout rather than a stored number.

Layout is reset for every test by clearing the home prefs file while the app is stopped,
so a test never inherits the previous one's cards-per-row or hidden sections.

    python scripts/tests/run.py --device SERIAL --group home-customise
    python scripts/tests/run.py --all --group home-customise
    python scripts/tests/run.py --device SERIAL --test home_customise_cards_per_row
"""
from __future__ import annotations

import html
import json
import os
import re
import sys
import time

sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
from framework import keys  # noqa: E402

# The presentation settings live in their own file, so clearing it restores the defaults
# without touching the speed-dial library (groups, sites) or the app's main prefs.
_PREFS_FILE = "shared_prefs/apex_home_prefs.xml"
_EMPTY_PREFS = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n</map>\n"
_SETTINGS_KEY = "home_settings_v1"

GEAR_DESC = "Customise home"

#: The tool bar's Home button ("Home. Double-tap to go to home …"). Tapping it is the app's
#: own way back to the Compose home from a page: no new tab, no BACK (which leaves the
#: app), no relaunch.
HOME_BUTTON_DESC = "Home. Double-tap"
FAVORITES_TAB_PREFIX = "Favorites ("

#: Anime's six tiles — the first group, so its row geometry is the cards-per-row probe.
ANIME_LABELS = ["AniList", "MyAnimeList", "Crunchyroll", "Kitsu", "HIDIVE", "WEBTOON"]


KEY_CTRL_LEFT = 113
KEY_T = 48


# ── state channel: the settings blob ─────────────────────────────────────────

def _settings(device) -> dict:
    """The stored home settings, or ``{}`` when nothing has been written yet."""
    try:
        xml = device.read_prefs(_PREFS_FILE)
    except Exception:
        return {}
    match = re.search(r'name="' + _SETTINGS_KEY + r'">(.*?)</string>', xml, re.S)
    if not match:
        return {}
    try:
        return json.loads(html.unescape(match.group(1)))
    except Exception:
        return {}


def _await_settings(device, predicate, timeout: float = 6.0) -> dict:
    """Poll the (cheap) prefs file until the write shows up — ``apply()`` is async."""
    deadline = time.time() + timeout
    current = _settings(device)
    while time.time() < deadline:
        current = _settings(device)
        if predicate(current):
            return current
        time.sleep(0.3)
    return current


# ── state channel: the accessibility tree (one explicit snapshot at a time) ──

def _snap(device, tries: int = 3):
    """One UI dump. Expensive: take it once and pass it to every lookup below.

    Web page content is dropped: the browser keeps the speed-dial page's WebView in the
    hierarchy underneath the Compose home, at real coordinates, so its greeting and tile
    text would otherwise read as if the home were showing it.

    An EMPTY tree is never a real state here — the tool bar alone guarantees nodes — so it
    means uiautomator lost its accessibility registration for that attempt (the device
    logs "UiAutomationService ... already registered!" and the dump exits instantly). Keep
    asking instead of letting the callers read an empty screen as "the home is gone".
    """
    nodes = []
    for attempt in range(tries):
        nodes = device.nodes(skip_subtrees=("android.webkit.WebView",))
        if nodes:
            return nodes
        if attempt < tries - 1:
            time.sleep(1.5)
    return nodes


def _texts(nodes) -> set[str]:
    return {(n.text or "").strip() for n in nodes if (n.text or "").strip()}


def _has(nodes, fragment: str, exact: bool = False) -> bool:
    return _find(nodes, fragment, exact=exact) is not None


def _find(nodes, fragment: str, exact: bool = False, lowest: bool = False):
    """Nodes whose text matches; ``lowest`` picks the bottom-most candidate.

    A sheet renders *over* the home screen and both trees stay in the dump, so a label
    like "Favorites" or a group name exists twice. Bottom-most is the sheet, which is
    what a sheet assertion means.
    """
    matches = []
    for node in nodes:
        text = (node.text or "").strip()
        if not text or not node.bounds:
            continue
        if (text == fragment) if exact else (fragment.lower() in text.lower()):
            matches.append(node)
    if not matches:
        return None
    return max(matches, key=lambda n: n.bounds[1]) if lowest else matches[0]


def _find_desc(nodes, fragment: str):
    for node in nodes:
        if fragment.lower() in (node.desc or "").lower() and node.bounds:
            return node
    return None


def _tap(device, node, wait: float = 0.8) -> None:
    x1, y1, x2, y2 = node.bounds
    device.tap((x1 + x2) // 2, (y1 + y2) // 2, wait=wait)


def _require(nodes, fragment: str, exact: bool = False, lowest: bool = False):
    node = _find(nodes, fragment, exact=exact, lowest=lowest)
    assert node is not None, f"no node with text {fragment!r} on screen"
    return node


def _require_desc(nodes, fragment: str):
    node = _find_desc(nodes, fragment)
    assert node is not None, f"no node with content-desc {fragment!r} on screen"
    return node


# ── navigation ───────────────────────────────────────────────────────────────

def _ensure_home(device, timeout: float = 25.0) -> None:
    """Land on the Compose home from wherever the app happens to be.

    Never walk back with BACK to get here: from the home screen BACK leaves the app, and
    the stray tap that follows lands on the launcher's search bar, opening the Google
    overlay — whose own search field then blocks uiautomator dumps for the rest of the run
    (every later test reads 0 bytes). Never press Ctrl+T either: that opens a NEW tab (so
    the runner's per-test tab hygiene closes it again) instead of selecting the home.

    A relaunch alone is not enough, because the app restores whichever tab was selected
    when it stopped — often a page left by the previous test. The tool bar's own Home
    button is the reliable route, and it is what a user would press.
    """
    def home_here() -> bool:
        # The gear alone is the readiness signal. Requiring the Quick Access grid too was
        # tried and made things worse: a dump that comes back empty for one attempt then
        # failed the whole helper ("home screen did not appear") even though the home was
        # fine, and _snap now retries those.
        return _find_desc(_snap(device), GEAR_DESC) is not None

    def wait_home(budget: float = 14.0, step: float = 1.2) -> bool:
        """Poll until the home is ready; each probe is one (slow) dump."""
        deadline = time.monotonic() + budget
        while True:
            if home_here():
                return True
            if time.monotonic() >= deadline:
                return False
            time.sleep(step)

    device.settle(timeout=timeout)
    if device.foreground_package() != device.package:
        device.restart(wait=6)
        device.settle(timeout=timeout)
    if wait_home():
        return
    # A restored page tab is covering the home: press the tool bar's Home button.
    for _ in range(2):
        button = _find_desc(_snap(device), HOME_BUTTON_DESC)
        if button is None:
            break
        _tap(device, button, wait=1.6)
        if wait_home():
            return
    device.restart(wait=6)
    device.settle(timeout=timeout)
    assert wait_home(), "home screen did not appear"


def _reset(device) -> None:
    """Stop the app, clear the presentation settings, relaunch, land on the home screen."""
    device.force_stop()
    device.write_prefs(_PREFS_FILE, _EMPTY_PREFS)
    device.launch(wait=6)
    _ensure_home(device)


def _open_customise(device, home_nodes):
    """Tap the gear (bounds from the home snapshot) and snapshot the sheet.

    The sheet slides in over the home screen, so the first dump after the tap can
    still carry the home tree alone. Snapshot in a short loop so the animation has
    time to settle instead of betting the sheet on one fixed sleep.
    """
    _tap(device, _require_desc(home_nodes, GEAR_DESC), wait=1.0)
    for attempt in range(3):
        nodes = _snap(device)
        if _has(nodes, "Cards per row", exact=True):
            return nodes
        if attempt < 2:
            time.sleep(0.9)
    raise AssertionError("Customise Home sheet did not open")


def _scroll_sheet(device, times: int = 2) -> None:
    """Swipe the sheet's content up so the group-order list and Reset come into view."""
    width, height = device.screen_size()
    for _ in range(times):
        device.swipe(width // 2, int(height * 0.80), width // 2, int(height * 0.42), ms=320, wait=0.7)


def _scroll_until(device, finder, max_swipes: int = 3):
    """Scroll the sheet one step at a time until ``finder(nodes)`` is truthy.

    The sheet is taller than the screen, and how far it scrolls is device-dependent, so
    a fixed number of swipes either leaves the target below the fold or scrolls it off
    the top. Returns the last snapshot either way so the caller reports a real failure.
    """
    nodes = _snap(device)
    for _ in range(max_swipes):
        if finder(nodes):
            return nodes
        _scroll_sheet(device, times=1)
        nodes = _snap(device)
    return nodes


def _segment(sheet_nodes, options: list[str]):
    """The node for ``options[-1]`` in the single row that holds *all* the options.

    A segmented control is identified by its labels sharing one line — the home grid
    behind the sheet also has single-digit count nodes ("4", "5"), but never four of
    them on one baseline.
    """
    rows: dict[int, set[str]] = {}
    for node in sheet_nodes:
        text = (node.text or "").strip()
        if text in options and node.bounds:
            rows.setdefault(node.bounds[1] // 6, set()).add(text)
    for key, texts in rows.items():
        if texts >= set(options):
            target = options[-1]
            for node in sheet_nodes:
                if ((node.text or "").strip() == target and node.bounds
                        and node.bounds[1] // 6 == key):
                    return node
    return None


def _close_sheet(device, sheet_nodes) -> None:
    done = _find(sheet_nodes, "Done", exact=True)
    if done is None:
        device.key(keys.BACK, wait=1.0)
    else:
        _tap(device, done, wait=1.2)
    nodes = _snap(device)
    assert not _has(nodes, "Cards per row", exact=True), "Customise Home sheet did not dismiss"
    return nodes


_ADD_FAVORITE_RE = re.compile(r"^Add (.+) to favorites$")


def _star_a_site(device, favs_nodes):
    """Star the first site the favorites tab offers; returns ``(title, url)``.

    The tab lists whatever is in the library, so no site name can be hardcoded here —
    which sites exist depends on where the run starts. Top-most row first, because the
    list is lazy: only the rows that fit on screen are in the dump at all.
    """
    ordered = sorted(favs_nodes, key=lambda n: n.bounds[1] if n.bounds else 10 ** 6)
    for node in ordered:
        match = _ADD_FAVORITE_RE.match((node.desc or "").strip())
        if match and node.bounds:
            title = match.group(1)
            _tap(device, node, wait=1.0)
            stored = _await_settings(device, lambda s: bool(s.get("favorites")))
            favorites = stored.get("favorites") or []
            assert favorites, f"starring {title!r} stored no favorite"
            return title, favorites[-1]
    raise AssertionError("the favorites tab offered no 'Add <site> to favorites' star")


def _close_manage(device, timeout: float = 5.0):
    """Dismiss the Manage Library sheet and return a fresh home snapshot.

    Done is the sheet's own control, so prefer it; BACK stays as the fallback for a build
    where the header has scrolled or the chip is out of reach.
    """
    done = _find(_snap(device), "Done", exact=True)
    if done is not None:
        _tap(device, done, wait=1.2)
    else:
        device.key(keys.BACK, wait=1.2)
    nodes = _snap(device)
    deadline = time.time() + timeout
    while time.time() < deadline and _has(nodes, "Manage Library", exact=True):
        device.key(keys.BACK, wait=1.2)
        nodes = _snap(device)
    assert not _has(nodes, "Manage Library", exact=True), "Manage Library did not dismiss"
    return nodes


def _row_widths(nodes, labels: list[str]) -> list[int]:
    """How many of ``labels`` share each row (same top edge, within a few px)."""
    rows: dict[int, int] = {}
    found = 0
    for label in labels:
        node = _find(nodes, label, exact=True)
        if node is None:
            continue
        found += 1
        key = node.bounds[1] // 8  # tolerate a few px of baseline drift
        rows[key] = rows.get(key, 0) + 1
    assert found >= 3, f"expected the first group's tiles on screen, found {found} of {labels}"
    return sorted(rows.values(), reverse=True)


def _favorites_heading(nodes):
    return _find(nodes, "Favorites", exact=True)


# ── tests ────────────────────────────────────────────────────────────────────

def test_home_customise_sheet_opens(device, ctx: dict) -> None:
    """The gear next to the palette opens the Customise Home sheet."""
    _reset(device)
    home = _snap(device)
    assert _find_desc(home, GEAR_DESC) is not None, "the header should show a Customise (gear) button"

    sheet = _open_customise(device, home)
    texts = _texts(sheet)
    for expected in ("Customise Home", "Cards per row", "Show site names", "Tile shape",
                     "Greeting & mascot", "Protection card"):
        assert any(expected.lower() in t.lower() for t in texts), f"sheet is missing {expected!r}"

    _scroll_sheet(device)
    scrolled = _scroll_until(device, lambda n: _has(n, "Reset layout", exact=True))
    texts = _texts(sheet) | _texts(scrolled)
    for expected in ("Group order", "Reset layout"):
        assert any(expected.lower() in t.lower() for t in texts), \
            f"the sheet is missing {expected!r}"
    _close_sheet(device, scrolled)


def test_home_customise_cards_per_row(device, ctx: dict) -> None:
    """Cards per row re-flows the real grid, and the choice is stored."""
    _reset(device)
    home = _snap(device)
    default_rows = _row_widths(home, ANIME_LABELS)
    assert default_rows[0] >= 3, f"unexpected default row layout: {default_rows}"

    sheet = _open_customise(device, home)
    five = _segment(sheet, ["Auto", "3", "4", "5"])
    assert five is not None, "could not find the 5-cards segment in the 'Cards per row' control"
    _tap(device, five, wait=0.8)
    stored = _await_settings(device, lambda s: s.get("cardsPerRow") == 5)
    assert stored.get("cardsPerRow") == 5, f"picking 5 cards per row did not store it: {stored}"

    after = _close_sheet(device, sheet)
    five_rows = _row_widths(after, ANIME_LABELS)
    assert five_rows[0] == 5, f"5-per-row should put five Anime tiles on the first row, got {five_rows}"

    # And it is a saved setting, not just an in-memory preference.
    device.restart(wait=6)
    _ensure_home(device)
    assert _settings(device).get("cardsPerRow") == 5, "cards-per-row did not survive a relaunch"


def test_home_customise_hide_labels(device, ctx: dict) -> None:
    """'Show site names' off removes the tile captions but keeps the group headers."""
    _reset(device)
    home = _snap(device)
    assert _find(home, "AniList", exact=True) is not None, "tile labels should be visible by default"

    sheet = _open_customise(device, home)
    _tap(device, _require(sheet, "Show site names"), wait=0.8)
    assert _await_settings(device, lambda s: s.get("showLabels") is False).get("showLabels") is False, \
        "turning 'Show site names' off did not store the setting"

    after = _close_sheet(device, sheet)
    assert _find(after, "AniList", exact=True) is None, \
        "tile labels are still on screen after turning 'Show site names' off"
    assert _find(after, "Anime", exact=True) is not None, "group headers must survive labels being off"


def test_home_customise_sections_hidden_but_gear_reachable(device, ctx: dict) -> None:
    """Sections can all be hidden, and the settings entry point never goes away."""
    _reset(device)
    home = _snap(device)
    assert any("protection" in t.lower() for t in _texts(home)), "protection card should be visible"

    sheet = _open_customise(device, home)
    # One switch at a time, waiting for each pref to land. Tapping all three and only
    # then checking made a single miss look like a UI bug further down ("the greeting
    # is still there") instead of naming the switch that never flipped.
    for row, key in (("Greeting & mascot", "showHeader"),
                     ("Protection card", "showProtection"),
                     ("Quick Access heading", "showQuickAccessTitle")):
        _tap(device, _require(sheet, row), wait=0.6)
        flipped = _await_settings(device, lambda s, k=key: s.get(k) is False)
        assert flipped.get(key) is False, f"the {row!r} switch did not store {key}: {flipped}"

    after = _close_sheet(device, sheet)
    texts = _texts(after)
    assert not any("protection on" in t.lower() for t in texts), "protection card should be hidden"
    assert not any("quick access" in t.lower() for t in texts), "Quick Access heading should be hidden"
    assert not any(t.lower().startswith(("good morning", "good afternoon", "good evening", "hey, night owl"))
                   for t in texts), "greeting should be hidden"
    assert _find_desc(after, GEAR_DESC) is not None, \
        "the gear must stay with every section hidden, or the settings become unreachable"


def test_home_customise_reset_layout(device, ctx: dict) -> None:
    """"Reset layout" restores the display defaults — and leaves favorites alone."""
    _reset(device)
    # Pin something first: reset must not own the favorites.
    home = _snap(device)
    _tap(device, _require(home, "Manage", exact=True), wait=1.6)
    manage = _snap(device)
    _tap(device, _require(manage, FAVORITES_TAB_PREFIX, lowest=True), wait=1.0)
    favs = _snap(device)
    pinned_title, pinned_url = _star_a_site(device, favs)

    home = _close_manage(device)
    sheet = _open_customise(device, home)
    _tap(device, _require(sheet, "Show site names"), wait=0.6)
    _tap(device, _require(sheet, "Protection card"), wait=0.6)
    assert _await_settings(device, lambda s: s.get("showLabels") is False).get("showLabels") is False

    _scroll_sheet(device, times=2)
    scrolled = _scroll_until(device, lambda n: _has(n, "Reset layout", exact=True))
    _tap(device, _require(scrolled, "Reset layout", exact=True), wait=1.2)
    reset = _await_settings(device, lambda s: s.get("showLabels") is True)
    assert reset.get("showLabels") is True and reset.get("showProtection") is True, \
        f"Reset layout did not restore the display defaults: {reset}"
    assert pinned_url in (reset.get("favorites") or []), \
        f"Reset layout deleted the pinned favorite ({pinned_title}) — layout settings must not own them"

    after = _close_sheet(device, scrolled)
    assert _find(after, "AniList", exact=True) is not None, "Reset layout should bring the tile labels back"
    assert _favorites_heading(after) is not None, "the Favorites row should still be there after a reset"


def test_home_favorites_hidden_until_starred(device, ctx: dict) -> None:
    """No favorites means no Favorites section at all — not an empty row."""
    _reset(device)
    home = _snap(device)
    assert _favorites_heading(home) is None, "Favorites must not render while nothing is pinned"

    _tap(device, _require(home, "Manage", exact=True), wait=1.6)
    manage = _snap(device)
    assert _find(manage, FAVORITES_TAB_PREFIX) is not None, \
        "Manage Library should offer a Favorites tab"
    _tap(device, _require(manage, FAVORITES_TAB_PREFIX, lowest=True), wait=1.2)

    favs = _snap(device)
    title, pinned_url = _star_a_site(device, favs)
    assert pinned_url, f"the star did not pin {title!r}"

    home = _close_manage(device)
    heading = _favorites_heading(home)
    assert heading is not None, "pinning a site should reveal the Favorites section"
    anime = _find(home, "Anime", exact=True)
    assert anime is not None and heading.bounds[1] < anime.bounds[1], \
        "Favorites belong above the groups (under Quick Access)"


def test_home_favorites_from_tile_long_press(device, ctx: dict) -> None:
    """Long-pressing a tile is the shortcut: its menu can pin the site."""
    _reset(device)
    home = _snap(device)
    tile = _require(home, "AniList", exact=True)
    x1, y1, x2, y2 = tile.bounds
    cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
    device.swipe(cx, cy, cx, cy, ms=900, wait=1.2)

    menu = _snap(device)
    assert _find(menu, "Add to Favorites", exact=True) is not None, \
        "long-press should offer Add to Favorites"
    _tap(device, _require(menu, "Add to Favorites", exact=True), wait=1.0)

    stored = _await_settings(device, lambda s: "https://anilist.co" in (s.get("favorites") or []))
    assert "https://anilist.co" in (stored.get("favorites") or []), \
        "the tile menu did not pin the site"

    after = _snap(device)
    assert _favorites_heading(after) is not None, \
        "the Favorites section should appear after pinning from the tile menu"
    anilist = [n for n in after if (n.text or "").strip() == "AniList"]
    assert len(anilist) >= 2, "the pinned site should appear both in Favorites and in its own group"


def test_home_customise_group_order(device, ctx: dict) -> None:
    """'Move up' reorders the groups on the home screen (the D-pad path)."""
    _reset(device)
    home = _snap(device)
    anime = _require(home, "Anime", exact=True)
    movies = _require(home, "Movies & TV", exact=True)
    assert anime.bounds[1] < movies.bounds[1], "Anime ships first"

    sheet = _open_customise(device, home)
    scrolled = _scroll_until(
        device, lambda n: _find_desc(n, "Move Movies & TV up") is not None)
    _tap(device, _require_desc(scrolled, "Move Movies & TV up"), wait=1.0)
    stored = _await_settings(device, lambda s: (s.get("groupOrder") or [])[:2] == ["media", "anime"])
    assert (stored.get("groupOrder") or [])[:2] == ["media", "anime"], \
        f"the reorder did not store the new order: {stored.get('groupOrder')}"

    after = _close_sheet(device, scrolled)
    anime = _require(after, "Anime", exact=True)
    movies = _require(after, "Movies & TV", exact=True)
    assert movies.bounds[1] < anime.bounds[1], \
        "moving 'Movies & TV' up should place it above Anime on the home screen"

    # The order is a display setting, so it survives a relaunch.
    device.restart(wait=6)
    _ensure_home(device)
    assert (ordered_prefix := (_settings(device).get("groupOrder") or [])[:2]) == ["media", "anime"], \
        f"group order did not survive a relaunch: {ordered_prefix}"


def test_home_manage_sheet_done_reachable(device, ctx: dict) -> None:
    """The Manage Library header keeps its Done button on screen, and tapping it closes.

    The header Row holds a title block and the Done chip. The title block must yield width,
    otherwise the chip is pushed past the right edge: it disappears from the screen and from
    the accessibility tree, leaving a full-screen sheet with no visible way out.
    """
    _reset(device)
    home = _snap(device)
    _tap(device, _require(home, "Manage", exact=True), wait=1.6)

    sheet = _snap(device)
    done = _require(sheet, "Done", exact=True)
    width, _ = device.screen_size()
    assert done.bounds[2] <= width, \
        f"the Done button is clipped at the right edge ({done.bounds} on a {width}px screen)"

    _tap(device, done, wait=1.4)
    after = _snap(device)
    assert not _has(after, "Manage Library", exact=True), \
        "tapping Done left Manage Library open"

# --- Registration -----------------------------------------------------------

FEATURE_GROUPS = {
    "home-customise": [
        test_home_customise_sheet_opens,
        test_home_customise_cards_per_row,
        test_home_customise_hide_labels,
        test_home_customise_sections_hidden_but_gear_reachable,
        test_home_manage_sheet_done_reachable,
        test_home_customise_reset_layout,
        test_home_favorites_hidden_until_starred,
        test_home_favorites_from_tile_long_press,
        test_home_customise_group_order,
    ],
}

ALL_TESTS = [t for group in FEATURE_GROUPS.values() for t in group]

TEST_DESCRIPTIONS = {
    "test_home_customise_sheet_opens": "Gear in the header opens the Customise Home sheet; all sections reachable",
    "test_home_customise_cards_per_row": "Cards-per-row re-flows the grid and survives a relaunch",
    "test_home_customise_hide_labels": "Show site names off hides tile captions, keeps group headers",
    "test_home_customise_sections_hidden_but_gear_reachable": "Sections hide independently; the gear stays reachable",
    "test_home_manage_sheet_done_reachable": "Manage Library keeps its Done button on screen, and Done dismisses the sheet",
    "test_home_customise_reset_layout": "Reset layout restores display defaults without unpinning favorites",
    "test_home_favorites_hidden_until_starred": "No favorites = no row; starring in Manage Library reveals it above the groups",
    "test_home_favorites_from_tile_long_press": "Long-press a tile to pin it; it then shows in Favorites and its group",
    "test_home_customise_group_order": "Moving a group up reorders the home screen, and the order persists",
}
