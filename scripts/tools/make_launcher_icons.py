#!/usr/bin/env python3
"""Turn one square source image into a complete Android launcher-icon set.

Builds everything the app's adaptive + legacy icons need from a single square PNG:

    mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.webp         legacy, square
    mipmap-{...}/ic_launcher_round.webp                              legacy, circular
    drawable-{mdpi,...,xxxhdpi}/ic_launcher_foreground.png           adaptive foreground
    drawable-{...}/ic_launcher_monochrome.png                        themed (Android 13+) icon

The adaptive foreground is drawn on a transparent 108dp canvas with the artwork
fitted into the 66dp safe zone that every launcher mask guarantees, because the
system crops the outer 108-66dp on a circle/squircle.

Background keying: the IP-as-Logo skill guarantees one flat background colour, so
``--key-background`` can knock it out (with ``--tolerance`` slack for anti-aliased
edges) to produce the transparent foreground/monochrome layers. Without it the
source is used as-is and only the legacy icons are meaningful.

Nothing is written to res/ unless ``--apply`` is passed; the default is a dry run
into ``--out`` (default: .temp/icon-build) so you can inspect before committing.

    python scripts/tools/make_launcher_icons.py icon.png
    python scripts/tools/make_launcher_icons.py icon.png --key-background "#2A2F4A" --apply
    python scripts/tools/make_launcher_icons.py icon.png --name ic_launcher_agent --apply

Requires Pillow (pip install Pillow).
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

try:
    from PIL import Image, ImageChops, ImageDraw
except ImportError:  # pragma: no cover
    print("Pillow is required: python -m pip install Pillow", file=sys.stderr)
    raise SystemExit(2)

REPO = Path(__file__).resolve().parents[2]
RES = REPO / "app" / "src" / "main" / "res"

# Legacy launcher icon sizes, in px, per density bucket.
LEGACY = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
# Adaptive layers are a 108dp canvas; the visible safe zone is the middle 66dp.
ADAPTIVE_DP = 108
SAFE_DP = 66


def parse_hex(value: str) -> tuple[int, int, int]:
    v = value.strip().lstrip("#")
    if len(v) == 8:
        v = v[2:]  # drop alpha if supplied
    if len(v) != 6:
        raise argparse.ArgumentTypeError(f"expected #RRGGBB, got {value!r}")
    return tuple(int(v[i:i + 2], 16) for i in (0, 2, 4))


def key_out_background(img: Image.Image, rgb: tuple[int, int, int], tolerance: int) -> Image.Image:
    """Make pixels within ``tolerance`` of the flat background transparent."""
    img = img.convert("RGBA")
    r, g, b = rgb
    # Distance from the background colour, per channel, as an 8-bit grey image.
    diff = None
    for channel, target in zip(img.split()[:3], (r, g, b)):
        d = ImageChops.difference(channel, Image.new("L", img.size, target))
        diff = d if diff is None else ImageChops.lighter(diff, d)
    # alpha = 0 where close to bg, 255 where far
    alpha = diff.point(lambda v: 0 if v <= tolerance else 255)
    out = img.copy()
    out.putalpha(ImageChops.multiply(img.split()[3], alpha))
    return out


def fit_square(img: Image.Image, size: int) -> Image.Image:
    return img.resize((size, size), Image.LANCZOS)


def circular(img: Image.Image, size: int) -> Image.Image:
    base = fit_square(img.convert("RGBA"), size)
    mask = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size * 4 - 1, size * 4 - 1), fill=255)
    mask = mask.resize((size, size), Image.LANCZOS)
    base.putalpha(ImageChops.multiply(base.split()[3], mask))
    return base


def adaptive_layer(img: Image.Image, size: int) -> Image.Image:
    """Centre the artwork inside the 66/108 safe zone of a transparent canvas."""
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    inner = max(1, round(size * SAFE_DP / ADAPTIVE_DP))
    art = fit_square(img.convert("RGBA"), inner)
    offset = (size - inner) // 2
    canvas.paste(art, (offset, offset), art)
    return canvas


def monochrome(img: Image.Image, size: int) -> Image.Image:
    """Android 13 themed icon: solid ink for the artwork, alpha as the mask."""
    layer = adaptive_layer(img, size)
    alpha = layer.split()[3]
    ink = Image.new("RGBA", layer.size, (0, 0, 0, 0))
    ink.putalpha(alpha)
    return ink


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__,
                                 formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("source", type=Path, help="Square source image (PNG/WebP/JPEG)")
    ap.add_argument("--name", default="ic_launcher",
                    help="Resource base name (default ic_launcher; e.g. ic_launcher_agent)")
    ap.add_argument("--key-background", type=parse_hex, default=None, metavar="#RRGGBB",
                    help="Flat background colour to knock out for the adaptive layers")
    ap.add_argument("--tolerance", type=int, default=28,
                    help="Per-channel slack for --key-background (0-255, default 28)")
    ap.add_argument("--out", type=Path, default=REPO / ".temp" / "icon-build",
                    help="Output root for the dry run (default .temp/icon-build)")
    ap.add_argument("--apply", action="store_true",
                    help="Write into app/src/main/res instead of the dry-run folder")
    args = ap.parse_args()

    if not args.source.is_file():
        print(f"Source not found: {args.source}", file=sys.stderr)
        return 2

    src = Image.open(args.source)
    if src.width != src.height:
        print(f"Warning: source is {src.width}x{src.height}, not square; it will be squashed.",
              file=sys.stderr)
    src = src.convert("RGBA")

    art = key_out_background(src, args.key_background, args.tolerance) if args.key_background else src
    layers = bool(args.key_background)

    root = RES if args.apply else args.out.resolve()
    written: list[Path] = []

    for bucket, px in LEGACY.items():
        d = root / f"mipmap-{bucket}"
        d.mkdir(parents=True, exist_ok=True)
        p = d / f"{args.name}.webp"
        fit_square(src, px).save(p, "WEBP", quality=95, method=6)
        written.append(p)

        p = d / f"{args.name}_round.webp"
        circular(src, px).save(p, "WEBP", quality=95, method=6)
        written.append(p)

    if not layers:
        print("No --key-background given: wrote legacy icons only "
              "(adaptive foreground/monochrome need a transparent artwork layer).")

    for bucket, px in LEGACY.items():
        size = round(px * ADAPTIVE_DP / 48)  # adaptive scales the same as 48dp legacy
        d = root / f"drawable-{bucket}"
        d.mkdir(parents=True, exist_ok=True)
        if layers:
            p = d / f"{args.name}_foreground.png"
            adaptive_layer(art, size).save(p, "PNG", optimize=True)
            written.append(p)

            p = d / f"{args.name}_monochrome.png"
            monochrome(art, size).save(p, "PNG", optimize=True)
            written.append(p)

    for p in written:
        print(f"{'APPLIED' if args.apply else 'wrote  '} {p.relative_to(REPO)}")

    if not args.apply:
        print(f"\nDry run — nothing in res/ changed. Re-run with --apply to install.")
    else:
        print("\nApplied. Rebuild and check the launcher:"
              "\n  python scripts/tools/install.py --build --all")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
