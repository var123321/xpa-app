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
# ConfigurationPreferences (tab bar style, hidden-toolbar, …) is NOT backed by the default
# prefs file. AppModule provides @PrefsPortrait with
# application.getSharedPreferences(application.portraitSharedPreferencesName()) =
# "<package>_preferences_portrait", and that file is only created on first write — so it may
# not exist at all on a fresh install. Writing config keys to the default file is silently
# ignored, which is how a horizontal tab bar looked "unreachable".
CONFIG_PREFS_FILE = "com.apex.browser.full.agent.debug_preferences_portrait.xml"
THEMES = ("DEFAULT", "LIGHT", "WHITE", "DARK", "BLACK")
ZINES = ("Paper", "Blush", "Sky", "Midnight", "Ember", "Moss", "Ivory", "Ice", "Forest")


def read_prefs(serial: str, package: str, prefs_file: str) -> str:
    out = subprocess.run(
        [adb._get_adb_bin(), "-s", serial, "exec-out", "run-as", package, "cat",
         f"shared_prefs/{prefs_file}"],
        capture_output=True, text=True, errors="replace",
    )
    if out.returncode != 0 or "<map" not in out.stdout:
        # Absent until the app writes it: start a well-formed file ourselves. Note the
        # explicit closing tag — patch_typed() inserts before "</map>", so a self-closing
        # <map /> would silently swallow every --set entry.
        return "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n</map>\n"
    return out.stdout


def write_prefs(serial: str, package: str, prefs_file: str, xml: str) -> None:
    """Push a prefs file into the app's private shared_prefs via run-as.

    The app must be stopped, or it flushes its in-memory copy over the top on exit.
    """
    local = os.path.join(tempfile.gettempdir(), "fulguris_prefs.xml")
    with open(local, "w", encoding="utf-8", newline="\n") as handle:
        handle.write(xml)

    adb._adb(serial, ["push", local, "/data/local/tmp/fulguris_prefs.xml"])
    # run-as runs as the app uid, so it can write into the app's own shared_prefs.
    adb._adb(serial, ["shell", "run-as", package, "cp", "/data/local/tmp/fulguris_prefs.xml",
                      f"shared_prefs/{prefs_file}"])
    adb._adb(serial, ["shell", "rm", "-f", "/data/local/tmp/fulguris_prefs.xml"])


def remove_key(xml: str, key: str) -> str:
    """Drop a preference entry, whatever its type. The attribute form and the element-text
    form both have to be handled because, historically, this tool wrote both."""
    xml = re.sub(r'[ \t]*<(?:boolean|int|long|float|string) name="' + re.escape(key)
                 + r'"[^>]*/>[ \t]*\n', "", xml)
    xml = re.sub(r'[ \t]*<(?:boolean|int|long|float|string) name="' + re.escape(key)
                 + r'">.*?</(?:boolean|int|long|float|string)>[ \t]*\n', "", xml)
    return xml


def patch(xml: str, key: str, value: str) -> str:
    return patch_typed(xml, key, value, "string")


def patch_typed(xml: str, key: str, value: str, kind: str) -> str:
    """Replace (or add) a preference entry of the given element type.

    Two things bite here, and both are silent:

    - Android's writer emits a self-closing `<map />` for an empty preferences file, so
      normalise that first — there is otherwise no `</map>` to insert before.
    - The on-disk format differs by type. Strings are
      `<string name="key">value</string>`, but booleans, ints, longs and floats are
      `<boolean name="key" value="true" />` — an attribute, not element text. Writing
      `<boolean name="key">true</boolean>` produces a file that *looks* right and survives
      restarts, yet Android's parser skips the entry and the app quietly keeps its default.
    """
    xml = re.sub(r"<map\s*/>", "<map>\n</map>", xml)

    if kind == "string":
        pattern = re.compile(r'(<string name="' + re.escape(key) + r'">)(.*?)(</string>)')
        if pattern.search(xml):
            return pattern.sub(lambda m: m.group(1) + value + m.group(3), xml)
        return xml.replace("</map>", f'    <string name="{key}">{value}</string>\n</map>')

    pattern = re.compile(r'<' + kind + r' name="' + re.escape(key) + r'" value="[^"]*"\s*/>')
    if pattern.search(xml):
        return pattern.sub(f'<{kind} name="{key}" value="{value}" />', xml)
    return xml.replace("</map>", f'    <{kind} name="{key}" value="{value}" />\n</map>')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--theme", choices=THEMES)
    parser.add_argument("--zine", choices=ZINES)
    parser.add_argument("--set", action="append", default=[], metavar="KEY=VALUE",
                        help="set a CONFIG preference (repeatable), e.g. --set pref_key_tab_bar_in_drawer=false")
    parser.add_argument("--set-user", action="append", default=[], metavar="KEY=VALUE",
                        help="set a preference in the default (user) prefs file, "
                             "e.g. --set-user pref_key_logs=true")
    parser.add_argument("--unset", action="append", default=[], metavar="KEY",
                        help="remove a CONFIG preference (repeatable)")
    parser.add_argument("--unset-user", action="append", default=[], metavar="KEY",
                        help="remove a preference from the default (user) prefs file (repeatable)")
    parser.add_argument("--clear-config", action="store_true",
                        help="delete the config prefs file entirely, restoring built-in defaults")
    parser.add_argument("--show", action="store_true", help="print the current values only")
    parser.add_argument("--device")
    parser.add_argument("--all", action="store_true")
    args = parser.parse_args()

    serial = adb.resolve_devices(args.device, args.all)[0]
    package = adb.DEFAULT_PACKAGE

    # --set entries are configuration preferences, which live in the portrait prefs file.
    xml = read_prefs(serial, package, CONFIG_PREFS_FILE)

    if args.clear_config:
        # The file only exists once the app has written to it, so deleting it returns the
        # app to its built-in defaults. This is the reliable way to undo a --set experiment.
        adb.force_stop(serial, package)
        adb._adb(serial, ["shell", "run-as", package, "rm", "-f",
                          f"shared_prefs/{CONFIG_PREFS_FILE}"])
        adb.launch(serial, package, wait=6)
        print(f"removed {CONFIG_PREFS_FILE} (config preferences back to defaults)")
        return

    for assignment in args.set:
        key, _, value = assignment.partition("=")
        if not key or not _:
            raise SystemExit(f"--set expects KEY=VALUE, got {assignment!r}")
        if value.lower() in ("true", "false"):
            xml = patch_typed(xml, key, value.lower(), "boolean")
        else:
            xml = patch_typed(xml, key, value, "string")

    if not (args.show or (not args.theme and not args.zine and not args.set and not args.set_user)):
        adb.force_stop(serial, package)
        write_prefs(serial, package, CONFIG_PREFS_FILE, xml)

    # Theme and zine stay in the user's default prefs.
    xml = read_prefs(serial, package, PREFS_FILE)
    current_theme = re.search(r'name="pref_key_theme">(.*?)<', xml)
    current_zine = re.search(r'name="pref_key_homepage_zine_theme">(.*?)<', xml)
    print(f"current: theme={current_theme.group(1) if current_theme else '?'} "
          f"zine={current_zine.group(1) if current_zine else '?'}")

    if args.show or (not args.theme and not args.zine and not args.set and not args.set_user and not args.unset):
        config_xml = read_prefs(serial, package, CONFIG_PREFS_FILE)
        for key in ("pref_key_tab_bar_in_drawer", "pref_key_tab_bar_vertical", "pref_key_logs"):
            found = re.search(r'name="' + key + r'">(.*?)<', config_xml)
            print(f"config: {key}={found.group(1) if found else '(unset)'}")
        found = re.search(r'name="pref_key_logs">(.*?)<', xml)
        print(f"user: pref_key_logs={found.group(1) if found else '(unset)'}")
        return

    if args.theme:
        xml = patch(xml, "pref_key_theme", args.theme)
    if args.zine:
        xml = patch(xml, "pref_key_homepage_zine_theme", args.zine)
    for assignment in args.set_user:
        key, _, value = assignment.partition("=")
        if not key or not _:
            raise SystemExit(f"--set-user expects KEY=VALUE, got {assignment!r}")
        if value.lower() in ("true", "false"):
            xml = patch_typed(xml, key, value.lower(), "boolean")
        else:
            xml = patch_typed(xml, key, value, "string")
    for key in args.unset_user:
        xml = remove_key(xml, key)

    adb.force_stop(serial, package)
    write_prefs(serial, package, PREFS_FILE, xml)

    adb.launch(serial, package, wait=6)
    print(f"applied: theme={args.theme or '(unchanged)'} zine={args.zine or '(unchanged)'}")
    for assignment in args.set:
        key, _, value = assignment.partition("=")
        print(f"applied: {key}={value}")
    for assignment in args.set_user:
        key, _, value = assignment.partition("=")
        print(f"applied: {key}={value}")


if __name__ == "__main__":
    main()
