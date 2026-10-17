#!/usr/bin/env python3
"""Dump the on-device toolbar view hierarchy with bounds.

Prints every accessibility node whose class or label looks toolbar related so we can
verify real geometry (address field vs. action buttons, touch target sizes) instead of
guessing from the XML.

Usage:
    python scripts/tests/dump_toolbar.py [--device SERIAL] [--all] [--filter SUBSTR]
"""

import argparse
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from tools import adb  # noqa: E402

TOOLBAR_HINTS = (
    "reload", "tabs", "menu", "search", "ssl", "url", "quick", "home", "back", "forward",
    "clear", "stop", "progress", "address",
)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--device", help="adb serial")
    parser.add_argument("--all", action="store_true", help="every connected device")
    parser.add_argument("--filter", default="", help="only nodes whose id/class/label contains this")
    args = parser.parse_args()

    serials = adb.resolve_devices(args.device, args.all)
    for serial in serials:
        print(f"=== {serial} ===")
        rows = []
        for node in adb.nodes(serial):
            if not node.bounds:
                continue
            label = f"{node.desc} {node.text}".strip()
            haystack = f"{label} {node.cls} {node.resource_id}".lower()
            if args.filter:
                if args.filter.lower() not in haystack:
                    continue
            elif not any(h in haystack for h in TOOLBAR_HINTS):
                continue
            left, top, right, bottom = node.bounds
            rows.append((top, left, right - left, bottom - top,
                         node.cls.split(".")[-1], node.resource_id.split("/")[-1], label))
        rows.sort()
        if not rows:
            print("  (no matching nodes)")
        for top, left, w, h, cls, rid, label in rows:
            print(f"  x={left:5d} y={top:5d} {w:4d}x{h:<4d} {cls:<26s} {rid:<26s} {label}")


if __name__ == "__main__":
    main()
