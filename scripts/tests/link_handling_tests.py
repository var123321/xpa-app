"""Tapping a homepage site card must load the site inside the app.

Regression tests for the "Launch third-party app?" prompt (and the follow-up
"Open in Chrome" system chooser) appearing when the user taps a plain
``https://`` website card on the homepage. Browsers such as Chrome register
domain-specific intent filters (authorities) for web URLs, which the
app-launch heuristic in ``IntentUtils.isSpecializedHandlerAvailable`` mistook
for dedicated non-browser apps — so every web link could pop the dialog.

Web links must always load in the app's own WebView. Only genuinely
non-web schemes (``intent://``, ``mailto:``, custom app schemes) may trigger
the third-party app launch flow.

Run with::

    python scripts/tests/run.py --device SERIAL --group link-handling
"""
from __future__ import annotations

import time

from framework import keys

HOME_URL = "apex://home"
# Readiness markers, checked against node text *or* content-desc. The redesign
# turned the labelled "Change Theme" button into an icon whose label is an
# aria-label ("Toggle theme"), and added a "Quick Access" heading, so a text-only
# "Change Theme" match is stale on current builds.
HOME_TEXT_MARKERS = ("Change Theme", "Quick Access")
HOME_DESC_MARKERS = ("Toggle theme", "Customise home")
# The card we tap: a well-known site whose domain many browsers register
# intent filters for (which is exactly what used to trigger the dialog). The
# homepage redesign shows YouTube in its first group; the IMDb card still
# exists but is only offered second (it can sit below the fold or be a legacy
# node behind the layout, which made a blind tap do nothing).
SITE_CANDIDATES = (("YouTube", "youtube.com"), ("IMDb", "imdb.com"))

DIALOG_MARKERS = ("Launch third-party app", "You will leave")


def _texts(device) -> list[str]:
    return [n.text for n in device.nodes() if n.text]


def _descs(device) -> list[str]:
    return [n.desc for n in device.nodes() if n.desc]


def _home_ready(device) -> bool:
    nodes = device.nodes()
    texts = [n.text for n in nodes if n.text]
    descs = [n.desc for n in nodes if n.desc]
    if any(m in t for t in texts for m in HOME_TEXT_MARKERS):
        return True
    return any(m in d for d in descs for m in HOME_DESC_MARKERS)


def _wait_for_home(device, timeout: float = 25.0) -> bool:
    deadline = time.time() + timeout
    while time.time() < deadline:
        if _home_ready(device):
            return True
        time.sleep(1.0)
    return _home_ready(device)


def _card_center(device) -> tuple[int, int] | None:
    """Center of a site card that is currently on screen (domain in its desc,
    or the site name as its text), in SITE_CANDIDATES order."""
    nodes = device.nodes()
    for title, domain in SITE_CANDIDATES:
        for n in nodes:
            if not n.bounds:
                continue
            label = (n.desc or "") + " " + (n.text or "")
            if domain in label.lower() or (n.text or "").strip() == title:
                l, t, r, b = n.bounds
                if b < 1400:  # above the bottom tool bar / off-screen rows
                    return (l + r) // 2, (t + b) // 2, title, domain
    return None


def test_site_card_opens_in_app(device, ctx: dict) -> None:
    """Tapping a homepage site card loads it in-app: no third-party dialog, no chooser."""
    device.restart(wait=6.0)
    device.navigate(HOME_URL)
    assert _wait_for_home(device), (
        "homepage did not render (no 'Quick Access' heading and no theme/home button)"
    )

    card = _card_center(device)
    assert card, "no site card visible on the homepage"
    x, y, site_label, site_domain = card
    device.tap(x, y, wait=0.5)

    # Poll briefly: the bug popped the dialog (or left the app) almost at once,
    # while a healthy load needs a few seconds to swap the address-bar label.
    deadline = time.time() + 12.0
    dialog_texts: list[str] = []
    loaded = False
    while time.time() < deadline:
        texts = _texts(device)
        dialog_texts = [t for t in texts if any(m in t for m in DIALOG_MARKERS)]
        assert not dialog_texts, (
            f"'Launch third-party app' dialog appeared after tapping the {site_label} "
            f"card (nodes: {dialog_texts!r})"
        )
        assert device.foreground_package() == device.package, (
            f"app left the foreground after tapping the {site_label} card "
            f"(top: {device.foreground_package()!r})"
        )
        label = device.field_text().lower()
        if site_domain in label or site_label.lower() in label:
            loaded = True
            break
        time.sleep(0.8)

    assert loaded, (
        f"{site_label} did not load in the app within 12s (address label: "
        f"{device.field_text()!r})"
    )


def _error_texts(device) -> list[str]:
    return [
        t for t in _texts(device)
        if "ERR_UNKNOWN_URL_SCHEME" in t or "Webpage not available" in t
    ]


def test_internal_pages_render_after_scheme_rename(device, ctx: dict) -> None:
    """Every apex:// internal page loads instead of hitting the WebView error page."""
    device.restart(wait=6.0)
    for url in ("apex://home", "apex://bookmarks", "apex://history", "apex://downloads"):
        device.navigate(url)
        device.settle(timeout=20)
        errors = _error_texts(device)
        assert not errors, f"{url} failed to load as an internal page (nodes: {errors!r})"
        assert device.field_node() is not None, f"{url} left the app without an address bar"


def test_stale_fulguris_url_is_dismissible(device, ctx: dict) -> None:
    """A URL stored under the pre-rebrand scheme must not leave the app unusable.

    Breakage from the scheme rename was accepted: a bookmark saved as
    ``fulguris://bookmarks`` no longer resolves. What must not happen is a blank
    screen with no chrome and no way back. This pins "chrome present, back works"
    and records whatever the browser actually renders for the stale URL.
    """
    device.restart(wait=6.0)
    device.navigate("apex://home")
    device.settle(timeout=20)

    device.navigate("fulguris://bookmarks")
    device.settle(timeout=20)
    assert device.field_node() is not None, "stale fulguris:// URL left no address bar"

    device.key(keys.BACK)
    device.navigate("https://example.com")
    device.settle(timeout=25)
    assert "example.com" in device.field_text().lower(), (
        f"app was not usable after a stale fulguris:// URL (label: "
        f"{device.field_text()!r})"
    )


FEATURE_GROUPS = {
    "link-handling": [
        test_site_card_opens_in_app,
    ],
    "rebrand": [
        test_internal_pages_render_after_scheme_rename,
        test_stale_fulguris_url_is_dismissible,
    ],
}

ALL_TESTS = [t for group in FEATURE_GROUPS.values() for t in group]

TEST_DESCRIPTIONS = {
    "test_site_card_opens_in_app": (
        "Tapping a homepage site card loads the site in-app (no third-party app dialog)"
    ),
    "test_internal_pages_render_after_scheme_rename": (
        "apex:// internal pages load after the fulguris:// scheme rename"
    ),
    "test_stale_fulguris_url_is_dismissible": (
        "A pre-rebrand fulguris:// URL leaves the app usable (chrome present, back works)"
    ),
}
