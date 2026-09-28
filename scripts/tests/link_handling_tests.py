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

HOME_URL = "fulguris://home"
# Marker rendered by the homepage once it is ready ("Change Theme" button).
HOME_MARKER = "Change Theme"
# The card we tap: a well-known site whose domain many browsers register
# intent filters for (which is exactly what used to trigger the dialog).
SITE_LABEL = "IMDb"
SITE_DOMAIN = "imdb.com"

DIALOG_MARKERS = ("Launch third-party app", "You will leave")


def _texts(device) -> list[str]:
    return [n.text for n in device.nodes() if n.text]


def _descs(device) -> list[str]:
    return [n.desc for n in device.nodes() if n.desc]


def _wait_for_home(device, timeout: float = 25.0) -> bool:
    deadline = time.time() + timeout
    while time.time() < deadline:
        if HOME_MARKER in _texts(device):
            return True
        time.sleep(1.0)
    return HOME_MARKER in _texts(device)


def _card_center(device) -> tuple[int, int] | None:
    """Center of the IMDb site card (row with the domain in its content-desc)."""
    for n in device.nodes():
        if n.bounds and SITE_DOMAIN in (n.desc or ""):
            l, t, r, b = n.bounds
            return (l + r) // 2, (t + b) // 2
    return None


def test_site_card_opens_in_app(device, ctx: dict) -> None:
    """Tapping a homepage site card loads it in-app: no third-party dialog, no chooser."""
    device.restart(wait=6.0)
    device.navigate(HOME_URL)
    assert _wait_for_home(device), "homepage did not render (no 'Change Theme' marker)"

    center = _card_center(device)
    assert center, f"{SITE_LABEL} card not found on the homepage"
    device.tap(*center, wait=0.5)

    # Poll briefly: the bug popped the dialog (or left the app) almost at once,
    # while a healthy load needs a few seconds to swap the address-bar label.
    deadline = time.time() + 12.0
    dialog_texts: list[str] = []
    loaded = False
    while time.time() < deadline:
        texts = _texts(device)
        dialog_texts = [t for t in texts if any(m in t for m in DIALOG_MARKERS)]
        assert not dialog_texts, (
            f"'Launch third-party app' dialog appeared after tapping the {SITE_LABEL} "
            f"card (nodes: {dialog_texts!r})"
        )
        assert device.foreground_package() == device.package, (
            f"app left the foreground after tapping the {SITE_LABEL} card "
            f"(top: {device.foreground_package()!r})"
        )
        label = device.field_text().lower()
        if SITE_DOMAIN in label or SITE_LABEL.lower() in label:
            loaded = True
            break
        time.sleep(0.8)

    assert loaded, (
        f"{SITE_LABEL} did not load in the app within 12s (address label: "
        f"{device.field_text()!r})"
    )


FEATURE_GROUPS = {
    "link-handling": [
        test_site_card_opens_in_app,
    ],
}

ALL_TESTS = [t for group in FEATURE_GROUPS.values() for t in group]

TEST_DESCRIPTIONS = {
    "test_site_card_opens_in_app": (
        "Tapping a homepage site card loads the site in-app (no third-party app dialog)"
    ),
}
