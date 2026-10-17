#!/usr/bin/env python3
"""Re-verify the two tab-switching reload tests after fixing them.

Two separate bugs made them unfixable-looking, both in the tests rather than the app:

1. `tab_entries()` returns tab TITLES ("Web browser - Wikipedia") while `field_text()`
   returns the address LABEL ("en.wikipedia.org"). Comparing them can never match, so the
   test reported "scrollable tab not found in tab list" with the tab sitting right there.
   Now matched with `_tab_matching_label()`, which compares on a token of the label
   appearing in the title.

2. Opening the tab drawer is animated. Calling `tab_entries()` straight after
   `open_tab_switcher()` returns [] because no `textTab` rows exist yet, which the test
   reported as "not found in tab list []". Now waited for with `_wait_tabs()`.

This prints each step's field text and the drawer's titles so the matching is visible.
"""

import os
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from tools import adb  # noqa: E402
from tests.url_field_tests import _tab_matching_label  # noqa: E402

SCROLLABLE_URL = "https://en.wikipedia.org/wiki/Web_browser"
SHORT_URL = "example.com"


def wait_tabs(serial, timeout=12.0):
    deadline = time.time() + timeout
    while time.time() < deadline:
        entries = adb.tab_entries(serial)
        if entries:
            return entries
        time.sleep(0.5)
    return []


def main():
    serial = adb.resolve_devices(None, True)[0]
    package = adb.DEFAULT_PACKAGE

    print(f"1) navigate({SCROLLABLE_URL})")
    adb.navigate(serial, package, SCROLLABLE_URL)
    time.sleep(3)
    label = adb.field_text(serial)
    print(f"    field_text (label): {label!r}")

    print(f"2) navigate({SHORT_URL}, reset=False)")
    adb.navigate(serial, package, SHORT_URL, reset=False)
    time.sleep(3)
    print(f"    field_text (label): {adb.field_text(serial)!r}")

    print("3) open the drawer and wait for rows")
    assert adb.open_tab_switcher(serial), "tabs button not available"
    entries = wait_tabs(serial)
    print(f"    titles: {[t for t, _ in entries]}")

    target = _tab_matching_label(entries, label)
    print(f"    matched centre for {label!r}: {target}")
    print()
    print("    -> title/label pairs never match exactly; the token match does.")
    adb.key(serial, 4, 2)


if __name__ == "__main__":
    main()
