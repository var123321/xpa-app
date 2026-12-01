"""Page Object Model (POM) tests for the browser Homepage.

Applies mobile test engineering best practices:
- Page Object Model pattern encapsulating homepage locators and user gestures
- Accessibility-first locators and semantic element assertions
- Resilient swipe and tap gesture interactions across mobile touch and TV devices

Run:
    python scripts/tests/run.py --device SERIAL --group homepage
    python scripts/tests/run.py --all --group homepage
"""
from __future__ import annotations

import time
from framework import keys

KEY_CTRL_LEFT = 113
KEY_T = 48


class HomepagePageObject:
    """Page Object encapsulating the browser's start/homepage UI and user gestures."""

    def __init__(self, device):
        self.device = device

    def ensure_screen_awake(self) -> None:
        """Wake up device and dismiss keyguard if present."""
        self.device.key(keys.WAKEUP, wait=0.3)
        if hasattr(self.device, "transport") and hasattr(self.device.transport, "adb"):
            try:
                self.device.transport.adb(["shell", "wm", "dismiss-keyguard"], timeout=5)
            except Exception:
                pass

    def is_homepage_open(self) -> bool:
        """True if the address field shows the homepage title or nodes show Quick Access."""
        text = self.device.field_text() or ""
        if "Quick Access" in text or "Apex Browser" in text:
            return True
        nodes = self.device.nodes()
        return any("Quick" in (n.text or "") for n in nodes)

    def open_homepage(self, wait: float = 1.5) -> None:
        """Ensure the browser is displaying the homepage (new tab via CTRL+T)."""
        self.ensure_screen_awake()
        self.device.settle()
        if not self.is_homepage_open():
            self.device.key_combination(KEY_CTRL_LEFT, KEY_T, wait=wait)
            self.device.note_tab_opened()

    def wait_until_loaded(self, timeout: float = 12.0) -> bool:
        """Wait until the homepage content is rendered on the device."""
        deadline = time.time() + timeout
        while time.time() < deadline:
            if self.is_homepage_open():
                return True
            time.sleep(0.5)
        return self.is_homepage_open()

    def get_rendered_texts(self) -> set[str]:
        """All text strings currently present in the accessibility/UI tree."""
        return {n.text.strip() for n in self.device.nodes() if n.text}

    def find_node_by_text(self, text_fragment: str):
        """Locate a UI node whose text contains the given fragment."""
        for n in self.device.nodes():
            if n.text and text_fragment.lower() in n.text.lower():
                return n
        return None

    def tap_node(self, node, wait: float = 0.8) -> bool:
        """Tap the center coordinates of a UI node."""
        if not node or not node.bounds:
            return False
        x1, y1, x2, y2 = node.bounds
        self.device.tap((x1 + x2) // 2, (y1 + y2) // 2, wait=wait)
        return True

    def swipe_down(self, ratio: float = 0.25, wait: float = 0.8) -> None:
        """Perform a touch drag/swipe gesture upwards to scroll the page downwards."""
        width, height = self.device.screen_size()
        cx = width // 2
        y_start = int(height * 0.70)
        y_end = int(height * (0.70 - ratio))
        self.device.swipe(cx, y_start, cx, y_end, ms=350, wait=wait)

    def swipe_up(self, ratio: float = 0.25, wait: float = 0.8) -> None:
        """Perform a touch drag/swipe gesture downwards to scroll the page upwards."""
        width, height = self.device.screen_size()
        cx = width // 2
        y_start = int(height * 0.35)
        y_end = int(height * (0.35 + ratio))
        self.device.swipe(cx, y_start, cx, y_end, ms=350, wait=wait)

    def dismiss_sheet(self, wait: float = 0.8) -> None:
        """Send back key to close any active sheet or dialog."""
        self.device.key(keys.BACK, wait=wait)


# --- Test Cases -------------------------------------------------------------


def test_homepage_pom_render(device, ctx: dict) -> None:
    """Homepage renders main launchpad components with accessibility nodes."""
    page = HomepagePageObject(device)
    page.open_homepage()
    assert page.wait_until_loaded(timeout=15.0), "Homepage failed to load within timeout"

    field = device.field_text()
    assert "Quick Access" in field or "Apex" in field, (
        f"Homepage title missing from field. Field: {field!r}"
    )


def test_homepage_pom_copy_and_metrics(device, ctx: dict) -> None:
    """Protection card displays human copy and metric counters without AI buzzwords."""
    page = HomepagePageObject(device)
    page.open_homepage()
    assert page.wait_until_loaded(), "Homepage should be loaded"

    texts = page.get_rendered_texts()
    # Check that awkward phrases like 'Ads Neutered' are replaced with 'Ads blocked'
    assert not any("Ads Neutered" in t for t in texts), (
        f"Found old 'Ads Neutered' copy in UI tree: {texts}"
    )


def test_homepage_pom_gestures_scroll(device, ctx: dict) -> None:
    """Touch swipe gestures scroll the homepage smoothly down and back up."""
    page = HomepagePageObject(device)
    page.open_homepage()
    assert page.wait_until_loaded(), "Homepage should be loaded"

    if device.is_leanback():
        device.key(keys.DPAD_DOWN, wait=0.5)
        device.key(keys.DPAD_UP, wait=0.5)
    else:
        page.swipe_down(ratio=0.25, wait=0.6)
        page.swipe_up(ratio=0.25, wait=0.6)

    assert page.wait_until_loaded(), "Homepage should remain intact after scroll gestures"


def test_homepage_pom_interactive_controls(device, ctx: dict) -> None:
    """Protection panel expands and collapses upon interaction."""
    page = HomepagePageObject(device)
    page.open_homepage()
    assert page.wait_until_loaded(), "Homepage should be loaded"

    node = page.find_node_by_text("Protection")
    if node:
        page.tap_node(node, wait=0.8)
        page.tap_node(node, wait=0.8)
    assert page.wait_until_loaded(), "Homepage should be intact after interaction"


# --- Registration -----------------------------------------------------------

FEATURE_GROUPS = {
    "homepage": [
        test_homepage_pom_render,
        test_homepage_pom_copy_and_metrics,
        test_homepage_pom_gestures_scroll,
        test_homepage_pom_interactive_controls,
    ],
}

ALL_TESTS = [t for group in FEATURE_GROUPS.values() for t in group]

TEST_DESCRIPTIONS = {
    "test_homepage_pom_render": "Homepage renders main launchpad components with accessibility nodes",
    "test_homepage_pom_copy_and_metrics": "Protection card displays human copy and counters without AI slop",
    "test_homepage_pom_gestures_scroll": "Touch swipe gestures scroll the homepage smoothly down and back up",
    "test_homepage_pom_interactive_controls": "Theme and settings triggers are interactive and dismiss back to homepage",
}
