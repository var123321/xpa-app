#!/usr/bin/env python3
"""Capture the app's screens into a folder, one PNG per screen.

The browser's foreground is stolen constantly on this device (Settings, Facebook,
YouTube ... all show up as top activity) and the screen dozes, so a bare `screencap`
returns black or the wrong window. Every screenshot here goes through the same
wake-check-foreground-guard, and each one is skipped (not silently black) if the
browser is not in front when we go to shoot.

Usage:
    python scripts/tests/screenshot_screens.py --out .scratch/screens
"""

import argparse
import os
import subprocess
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from tools import adb  # noqa: E402

PKG = adb.DEFAULT_PACKAGE
MAIN = f"{PKG}/apex.browser.activity.MainActivity"

# From the toolbar geometry: pill spans y=2394..2590, chips at x=827..1177.
TABS_CHIP = (911, 2492)
BOLT_CHIP = (1093, 2492)
MOON_TOGGLE = (1160, 418)
FIELD = (400, 2480)


def shoot(serial: str, path: str) -> bool:
    """Screencap, but only after confirming the browser is actually in front."""
    fg = adb.foreground_package(serial)
    if fg != PKG:
        print(f"    SKIPPED: foreground is {fg}, not the browser")
        return False
    with open(path, "wb") as handle:
        subprocess.run([adb._get_adb_bin(), "-s", serial, "exec-out", "screencap", "-p"],
                       stdout=handle, stderr=subprocess.DEVNULL)
    size = os.path.getsize(path)
    if size < 20000:
        # A black screen compresses to almost nothing; that is the doze signature.
        print(f"    SKIPPED: {path} is only {size} bytes (screen off?)")
        os.remove(path)
        return False
    print(f"    ok -> {os.path.basename(path)} ({size // 1024} KB)")
    return True


def focus_browser(serial: str) -> bool:
    for _ in range(4):
        adb._adb(serial, ["shell", "am", "start", "-n", MAIN])
        time.sleep(3)
        if adb.foreground_package(serial) == PKG:
            return True
    return False


def open_new_tab(serial: str) -> None:
    """Open a fresh tab, which shows the homepage."""
    adb.tap(serial, *TABS_CHIP)
    time.sleep(2.5)
    # "+ New tab" is the pill in the drawer's bottom action bar.
    adb.tap(serial, 940, 2468)
    time.sleep(5)


def shot(name, serial, out, setup=None, needs_browser=True):
    if needs_browser and not focus_browser(serial):
        print(f"  {name}: browser would not come to the foreground")
        return False
    if setup:
        setup()
    return shoot(serial, os.path.join(out, name))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", default=".scratch/screens")
    args = parser.parse_args()
    os.makedirs(args.out, exist_ok=True)

    serial = adb.resolve_devices(None, True)[0]

    print("01 homepage (Midnight)")
    open_new_tab(serial)
    shot("01_home_midnight.png", serial, args.out, needs_browser=False)

    print("02 homepage (light / Paper)")
    shot("02_home_paper.png", serial, args.out, setup=lambda: adb.tap(serial, *MOON_TOGGLE))

    print("03 homepage back to Midnight")
    shot("03_home_midnight_back.png", serial, args.out, setup=lambda: adb.tap(serial, *MOON_TOGGLE))

    print("04 browser with a loaded page (idle toolbar)")
    shot("04_page_toolbar.png", serial, args.out,
         setup=lambda: adb.navigate(serial, PKG, "https://example.com"))

    print("05 address field focused (search overlay)")
    def focus_field():
        adb.navigate(serial, PKG, "https://example.com")
        time.sleep(3)
        adb.enter_edit(serial)
        time.sleep(2.5)
    shot("05_edit_overlay.png", serial, args.out, setup=focus_field)

    print("06 suggestion popup while typing")
    def type_in_field():
        adb.enter_edit(serial)
        time.sleep(2.5)
        adb.clear_field(serial)
        adb.type_text(serial, "wikipedia", wait=3.0)
        time.sleep(3)
    shot("06_suggestions.png", serial, args.out, setup=type_in_field)

    print("07 tab drawer (vertical tabs)")
    def open_drawer():
        adb.key(serial, 4)   # back out of the search overlay
        time.sleep(2)
        adb.tap(serial, *TABS_CHIP)
        time.sleep(3)
    shot("07_tab_drawer.png", serial, args.out, setup=open_drawer)

    print("08 toolbar menu")
    def open_menu():
        adb.key(serial, 4)
        time.sleep(2)
        adb.navigate(serial, PKG, "https://example.com")
        time.sleep(3)
        adb.tap(serial, *BOLT_CHIP)
        time.sleep(2.5)
    shot("08_toolbar_menu.png", serial, args.out, setup=open_menu)

    print("09 landscape (loaded page)")
    def rotate_landscape():
        adb._adb(serial, ["shell", "settings", "put", "system", "accelerometer_rotation", "0"])
        adb._adb(serial, ["shell", "settings", "put", "system", "user_rotation", "1"])
        time.sleep(4)
    shot("09_landscape.png", serial, args.out, setup=rotate_landscape)

    def rotate_portrait():
        adb._adb(serial, ["shell", "settings", "put", "system", "user_rotation", "0"])
        adb._adb(serial, ["shell", "settings", "put", "system", "accelerometer_rotation", "1"])
        time.sleep(4)
    rotate_portrait()

    print()
    print(f"done -> {os.path.abspath(args.out)}")
    for name in sorted(os.listdir(args.out)):
        print("  " + name)


if __name__ == "__main__":
    main()
