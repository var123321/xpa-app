#!/usr/bin/env python3
"""Switch the app theme (and homepage zine theme) without driving the UI.

The app stores both as plain strings in its default SharedPreferences
(`pref_key_theme` = the AppTheme enum name, `pref_key_homepage_zine_theme` = the zine name).
Writing them directly is far more deterministic than tapping through the theme sheet, and
it is the only practical way to check all four app themes in a row.

The app must be stopped while we rewrite the file, otherwise it flushes its in-memory copy
over the top on exit.

Usage:
    python scripts/tests/set_theme.py --theme LIGHT --zine Ivory
    python scripts/tests/set_theme.py --theme BLACK --zine Midnight
    python scripts/tests/set_theme.py --show
"""

import argparse
import os
import re
import subprocess
import sys
import tempfile
import time

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from tools import adb  # noqa: E402

PREFS_FILE = "com.apex.browser.full.agent.debug_preferences.xml"
THEMES = ("DEFAULT", "LIGHT", "WHITE", "DARK", "BLACK")
ZINES = ("Paper", "Blush", "Sky", "Midnight", "Ember", "Moss", "Ivory", "Ice", "Forest")


def read_prefs(serial: str, package: str) -> str:
    out = subprocess.run(
        [adb._get_adb_bin(), "-s", serial, "exec-out", "run-as", package, "cat",
         f"shared_prefs/{PREFS_FILE}"],
        capture_output=True, text=True, errors="replace",
    )
    if out.returncode != 0 or "<map" not in out.stdout:
        raise SystemExit(f"could not read prefs: {out.stderr.strip()}")
    return out.stdout


def patch(xml: str, key: str, value: str) -> str:
    return patch_typed(xml, key, value, "string")


def patch_typed(xml: str, key: str, value: str, kind: str) -> str:
    """Replace (or add) a preference entry of the given element type."""
    pattern = re.compile(r'(<' + kind + r' name="' + re.escape(key) + r'">)(.*?)(</' + kind + r'>)')
    if pattern.search(xml):
        return pattern.sub(lambda m: m.group(1) + value + m.group(3), xml)
    return xml.replace("</map>", f'    <{kind} name="{key}">{value}</{kind}>\n</map>')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--theme", choices=THEMES)
    parser.add_argument("--zine", choices=ZINES)
    parser.add_argument("--set", action="append", default=[], metavar="KEY=VALUE",
                        help="set any preference (repeatable), e.g. --set pref_key_tab_bar_in_drawer=false")
    parser.add_argument("--show", action="store_true", help="print the current values only")
    parser.add_argument("--device")
    parser.add_argument("--all", action="store_true")
    args = parser.parse_args()

    serial = adb.resolve_devices(args.device, args.all)[0]
    package = adb.DEFAULT_PACKAGE

    xml = read_prefs(serial, package)
    current_theme = re.search(r'name="pref_key_theme">(.*?)<', xml)
    current_zine = re.search(r'name="pref_key_homepage_zine_theme">(.*?)<', xml)
    print(f"current: theme={current_theme.group(1) if current_theme else '?'} "
          f"zine={current_zine.group(1) if current_zine else '?'}")
    if args.show or (not args.theme and not args.zine and not args.set):
        return

    if args.theme:
        xml = patch(xml, "pref_key_theme", args.theme)
    if args.zine:
        xml = patch(xml, "pref_key_homepage_zine_theme", args.zine)
    for assignment in args.set:
        key, _, value = assignment.partition("=")
        if not key or not _:
            raise SystemExit(f"--set expects KEY=VALUE, got {assignment!r}")
        # Booleans live in <boolean> elements, everything else in <string>.
        if value.lower() in ("true", "false"):
            xml = patch_typed(xml, key, value.lower(), "boolean")
        else:
            xml = patch_typed(xml, key, value, "string")

    adb.force_stop(serial, package)

    local = os.path.join(tempfile.gettempdir(), "fulguris_prefs.xml")
    with open(local, "w", encoding="utf-8", newline="\n") as handle:
        handle.write(xml)

    adb._adb(serial, ["push", local, "/data/local/tmp/fulguris_prefs.xml"])
    # run-as runs as the app uid, so it can write into the app's own shared_prefs.
    adb._adb(serial, ["shell", "run-as", package, "cp", "/data/local/tmp/fulguris_prefs.xml",
                      f"shared_prefs/{PREFS_FILE}"])
    adb._adb(serial, ["shell", "rm", "-f", "/data/local/tmp/fulguris_prefs.xml"])
    time.sleep(0.5)

    adb.launch(serial, package, wait=6)
    print(f"applied: theme={args.theme or '(unchanged)'} zine={args.zine or '(unchanged)'}")


if __name__ == "__main__":
    main()
