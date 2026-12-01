#!/usr/bin/env python3
"""Probe whether the app actually reads the config-preferences file.

The horizontal tab bar looked unreachable: setting pref_key_tab_bar_vertical=false in the
portrait prefs file did not change the layout. Rather than guess, check the plumbing with a
key that has an immediate, measurable effect.

`pref_key_pull_to_refresh=false` makes setupPullToRefresh() do:

    buttonReload.visibility = View.VISIBLE

...on a scrollable page that has finished loading. So on a loaded Wikipedia page the reload
button must be VISIBLE if (and only if) the config prefs file is being read.

Also prints the raw view line from `dumpsys activity top`, because a silent NOTFOUND usually
means the browser is not the foreground window at all — which is easy to mistake for "the app
ignored my pref".

Usage:
    python scripts/tests/probe_config_prefs.py
"""

import os
import subprocess
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from tools import adb  # noqa: E402

PROBE_URL = "https://en.wikipedia.org/wiki/Web_browser"


def foreground(serial):
    return adb.foreground_package(serial)


def main():
    serial = adb.resolve_devices(None, True)[0]
    package = adb.DEFAULT_PACKAGE

    print("Setting pref_key_pull_to_refresh=false ...")
    subprocess.run([sys.executable, os.path.join(os.path.dirname(__file__), "set_theme.py"),
                    "--set", "pref_key_pull_to_refresh=false"],
                   check=False, capture_output=True, text=True)

    # Bring the browser up and keep it there; a raw screencap or dumpsys taken while another
    # app is in front tells us nothing.
    for attempt in range(4):
        adb._adb(serial, ["shell", "am", "start", "-n",
                          f"{package}/apex.browser.activity.MainActivity"])
        time.sleep(3)
        if foreground(serial) == package:
            break
        print(f"  foreground is {foreground(serial)}; retrying")
    if foreground(serial) != package:
        raise SystemExit("could not bring the browser to the foreground")

    adb.navigate(serial, package, PROBE_URL)
    time.sleep(6)

    print(f"foreground: {foreground(serial)}")
    print(f"field text: {adb.field_text(serial)!r}")
    print(f"reload button state: {adb.reload_button_state(serial)}")
    print()
    print("interpretation")
    print("  VISIBLE  -> the config prefs file IS being read by the app")
    print("  GONE     -> read, but pull-to-refresh did not take effect")
    print("  NOTFOUND -> either the browser lost foreground, or no view line matched")

    # Show the actual view line so a NOTFOUND is never ambiguous.
    dump = subprocess.run([adb._get_adb_bin(), "-s", serial, "shell", "dumpsys", "activity", "top"],
                          capture_output=True, text=True, errors="replace").stdout
    for line in dump.splitlines():
        if "button_reload" in line:
            print()
            print("view line: " + line.strip()[:200])
            break
    else:
        print()
        print("no button_reload view line in dumpsys (browser not the top window?)")


if __name__ == "__main__":
    main()
