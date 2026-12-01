#!/usr/bin/env python3
"""Deliver an intent to the app on a device or all connected devices.

    python scripts/tools/intent.py --data "https://example.com"
    python scripts/tools/intent.py --data "apex://space/v1/<payload>"
    python scripts/tools/intent.py --data "apex://space/v1/<payload>" --explicit
    python scripts/tools/intent.py --text "look at this: apex://space/v1/<payload>"
    python scripts/tools/intent.py --action apex.browser.action.OPEN_CONFIGURATION --explicit

``--data`` sends an ``ACTION_VIEW`` with that URI (default). ``--text`` sends an
``ACTION_SEND`` / ``text/plain`` instead. Without ``--explicit`` the intent is
implicit, so it goes through the manifest's intent filters — which is how you
check that a filter really claims a scheme. ``--explicit`` targets the main
activity and bypasses filter matching.
"""
from __future__ import annotations

import argparse

import adb


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--device", help="Target a specific adb device serial")
    parser.add_argument("--all", action="store_true", help="Act on all connected devices")
    parser.add_argument("--action", default="android.intent.action.VIEW", help="Intent action for --data")
    parser.add_argument("--data", help="Intent data URI")
    parser.add_argument("--text", help="ACTION_SEND text payload")
    parser.add_argument("--explicit", action="store_true", help="Target the main activity (-n) instead of resolving filters")
    args = parser.parse_args()

    if args.data is None and args.text is None:
        parser.error("one of --data or --text is required")

    for serial in adb.resolve_devices(args.device, args.all):
        package = adb.detect_package(serial)
        if args.text is not None:
            output = adb.start_share_text(serial, package, args.text, explicit=args.explicit)
        elif args.action == "android.intent.action.VIEW" and not args.explicit:
            output = adb.start_data(serial, package, args.data)
        else:
            output = adb.start_data(serial, package, args.data, action=args.action, explicit=args.explicit)
        print(f"{adb.device_label(serial)} -> {output.strip() or '(no output)'}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
