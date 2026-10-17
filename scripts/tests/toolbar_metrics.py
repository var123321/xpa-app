#!/usr/bin/env python3
"""Check the floating toolbar's geometry against a screen size, without a device.

Reads the compiled dimen values straight out of the built APK (so it measures what will
actually run, not what the XML says), then lays the bar's row out the way LinearLayout
will and reports:

  * every control's touch target, checked against the 48dp platform minimum
  * the address field's resulting width in portrait and landscape
  * whether the row overflows on a narrow screen

Usage:
    python scripts/tests/toolbar_metrics.py
    python scripts/tests/toolbar_metrics.py --width-px 1240 --height-px 2772 --density 560
"""

import argparse
import os
import re
import subprocess
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from tools import adb  # noqa: E402

# Matches the compiled APK name produced by scripts/tools/build.py's variant.
APK_GLOB = "app/build/outputs/apk/slionsFullAgent/debug/*.apk"

# Touch-target floor from the Android accessibility guidelines.
MIN_TOUCH_DP = 48


def aapt2() -> str:
    sdk = os.environ.get("ANDROID_SDK_ROOT") or os.environ.get("ANDROID_HOME") or \
        os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk")
    for version in sorted(os.listdir(os.path.join(sdk, "build-tools")), reverse=True):
        candidate = os.path.join(sdk, "build-tools", version, "aapt2.exe")
        if os.path.exists(candidate):
            return candidate
    raise SystemExit("aapt2 not found in the Android SDK build-tools")


def compiled_dimens(apk: str) -> dict:
    out = subprocess.run([aapt2(), "dump", "resources", apk],
                         capture_output=True, text=True, errors="replace").stdout
    lines = out.split("\n")
    dims = {}
    for index, line in enumerate(lines):
        match = re.search(r"resource 0x[0-9a-f]+ dimen/(\S+)", line)
        if not match:
            continue
        value = re.search(r"([\d.]+)dp", lines[index + 1])
        if value:
            dims[match.group(1)] = float(value.group(1))
    return dims


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--width-px", type=int, default=1240, help="screen width in px")
    parser.add_argument("--height-px", type=int, default=2772, help="screen height in px")
    parser.add_argument("--density", type=int, default=560, help="screen density dpi")
    parser.add_argument("--cancel-dp", type=float, default=66.0,
                        help="measured width of the search screen's Cancel button")
    args = parser.parse_args()

    apk = None
    root = adb.repo_root()
    import glob
    matches = glob.glob(os.path.join(root, APK_GLOB))
    if not matches:
        raise SystemExit(f"no APK found matching {APK_GLOB} — build it first")
    apk = max(matches, key=os.path.getmtime)

    dims = compiled_dimens(apk)
    scale = args.density / 160.0
    portrait_w = args.width_px / scale
    landscape_w = args.height_px / scale

    bar = dims["settings_toolbar_height"]
    control = dims["settings_control_size"]
    chip = dims["settings_control_visual"]
    inset = dims["settings_toolbar_inset"]
    field_h = dims["settings_address_height"]
    radius_bar = dims["settings_radius_grouped"]
    radius_field = dims["settings_radius_row"]
    pad_start = dims["settings_space_s"]
    pad_end = dims["settings_space_xs"]
    gap = dims["settings_space_xs"]

    print(f"APK: {os.path.basename(apk)}")
    print(f"Screen: {args.width_px}x{args.height_px} px @ {args.density}dpi "
          f"=> {portrait_w:.1f} x {landscape_w:.1f} dp\n")

    print("Chrome metrics (from the compiled APK)")
    print(f"  bar height                {bar:>6.1f} dp")
    print(f"  bar corner radius         {radius_bar:>6.1f} dp")
    print(f"  address field height      {field_h:>6.1f} dp")
    print(f"  address field radius      {radius_field:>6.1f} dp "
          f"({'reads as a field, not a pill' if radius_field < field_h / 2 else 'PILL — too round'})")
    print(f"  chip circle (visible)     {chip:>6.1f} dp")
    print(f"  control touch target      {control:>6.1f} dp "
          f"({'OK' if control >= MIN_TOUCH_DP else 'BELOW 48dp MINIMUM'})")
    print(f"  field vertical inset      {(bar - field_h) / 2:>6.1f} dp\n")

    for label, width in (("portrait", portrait_w), ("landscape", landscape_w)):
        pill = width - 2 * inset
        content = pill - pad_start - pad_end
        # Normal mode: reload + tabs chip + bolt chip, each with a leading gap.
        fixed = 3 * control + 2 * gap
        field = content - fixed - gap
        # Search mode: Cancel replaces tabs + bolt and reload steps aside.
        search_field = content - args.cancel_dp - gap
        verdict = "OK" if field > 80 else "CRAMPED"
        print(f"{label} ({width:.0f}dp wide)")
        print(f"  pill width                {pill:>6.1f} dp")
        print(f"  row content width         {content:>6.1f} dp")
        print(f"  3 x {control:.0f}dp controls + gaps {fixed:>6.1f} dp")
        print(f"  address field width       {field:>6.1f} dp  ({verdict})")
        print(f"  address field (search)    {search_field:>6.1f} dp")
        print(f"  overflow                  {'YES' if field < 0 else 'no'}\n")

    print("Notes")
    print("  The bar is bottom-anchored and wrap_content, so the 2dp load line added")
    print("  above the pill grows the wrapper upward and does not move the pill.")


if __name__ == "__main__":
    main()
