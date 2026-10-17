#!/usr/bin/env python3
"""Capture the toolbar in a known state, for visual verification.

Closes any system panel first (the notification shade keeps stealing focus when we
poke the device with raw key events), restarts the app, optionally navigates, then
screenshots into --out.

Usage:
    python scripts/tests/capture_toolbar.py --out .scratch/x.png
    python scripts/tests/capture_toolbar.py --out .scratch/x.png --url https://example.com
    python scripts/tests/capture_toolbar.py --out .scratch/x.png --edit
    python scripts/tests/capture_toolbar.py --out .scratch/x.png --key 4
"""

import argparse
import os
import subprocess
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from tools import adb  # noqa: E402


def wake(serial: str) -> None:
    """Wake the screen and dismiss the keyguard — a dozing device captures black."""
    adb._adb(serial, ["shell", "input", "keyevent", "224"])  # KEYCODE_WAKEUP
    time.sleep(0.8)
    adb._adb(serial, ["shell", "wm", "dismiss-keyguard"])
    time.sleep(0.8)


def close_panels(serial: str) -> None:
    """Back out of the shade / any system panel until the app is focused again."""
    for _ in range(4):
        focus = adb.foreground_package(serial) or ""
        if focus == adb.DEFAULT_PACKAGE:
            return
        adb.key(serial, 4, wait=0.6)
    time.sleep(0.5)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", required=True, help="output png path")
    parser.add_argument("--device", help="adb serial")
    parser.add_argument("--all", action="store_true")
    parser.add_argument("--url", help="navigate to this url after launch")
    parser.add_argument("--edit", action="store_true", help="tap the address field to enter edit mode")
    parser.add_argument("--key", type=int, help="send this keycode before capturing")
    parser.add_argument("--settle", type=float, default=4.0, help="seconds to wait before capture")
    parser.add_argument("--no-restart", action="store_true")
    args = parser.parse_args()

    serial = adb.resolve_devices(args.device, args.all)[0]
    wake(serial)
    close_panels(serial)
    if not args.no_restart:
        adb.restart(serial, adb.DEFAULT_PACKAGE, wait=args.settle)
    if args.url:
        adb.navigate(serial, adb.DEFAULT_PACKAGE, args.url)
        time.sleep(args.settle)
    if args.edit:
        adb.enter_edit(serial)
        time.sleep(2.0)
    if args.key is not None:
        adb.key(serial, args.key, wait=1.5)

    out = os.path.abspath(args.out)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, "wb") as handle:
        proc = subprocess.run(
            [adb._get_adb_bin(), "-s", serial, "exec-out", "screencap", "-p"],
            stdout=handle,
            stderr=subprocess.PIPE,
        )
    print(f"{'ok' if proc.returncode == 0 else 'FAILED'} -> {out} ({os.path.getsize(out)} bytes)")


if __name__ == "__main__":
    main()
