#!/usr/bin/env python3
"""Crop and upscale a PNG with no third-party dependencies.

Screencaps are 1240x2772 RGBA; the floating toolbar is a ~200px strip at the bottom and is
unreadable once the whole screen is scaled down to view. This crops a region and scales it
up with nearest-neighbour so the pixels can be inspected directly.

Only handles what Android's `screencap` emits: 8-bit non-interlaced PNG, colour type 2
(RGB) or 6 (RGBA), filter types 0-4.

Usage:
    python scripts/tests/crop_png.py in.png out.png --x 0 --y 2300 --w 1240 --h 300 --scale 2
    python scripts/tests/crop_png.py in.png out.png --bottom 340 --scale 2
"""

import argparse
import struct
import sys
import zlib


def read_png(path):
    with open(path, "rb") as handle:
        data = handle.read()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise SystemExit(f"{path}: not a PNG")

    pos = 8
    idat = b""
    width = height = depth = colour = None
    while pos < len(data):
        (length,) = struct.unpack(">I", data[pos:pos + 4])
        kind = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if kind == b"IHDR":
            width, height, depth, colour, _comp, _filt, interlace = struct.unpack(">IIBBBBB", body)
            if depth != 8 or colour not in (2, 6) or interlace != 0:
                raise SystemExit(f"unsupported PNG: depth={depth} colour={colour} interlace={interlace}")
        elif kind == b"IDAT":
            idat += body
        elif kind == b"IEND":
            break

    channels = 4 if colour == 6 else 3
    raw = zlib.decompress(idat)
    stride = width * channels
    out = bytearray(width * height * channels)
    previous = bytearray(stride)
    offset = 0

    for row in range(height):
        filter_type = raw[offset]
        offset += 1
        line = bytearray(raw[offset:offset + stride])
        offset += stride
        if filter_type == 1:      # Sub
            for i in range(channels, stride):
                line[i] = (line[i] + line[i - channels]) & 0xFF
        elif filter_type == 2:    # Up
            for i in range(stride):
                line[i] = (line[i] + previous[i]) & 0xFF
        elif filter_type == 3:    # Average
            for i in range(stride):
                left = line[i - channels] if i >= channels else 0
                line[i] = (line[i] + ((left + previous[i]) >> 1)) & 0xFF
        elif filter_type == 4:    # Paeth
            for i in range(stride):
                a = line[i - channels] if i >= channels else 0
                b = previous[i]
                c = previous[i - channels] if i >= channels else 0
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                predictor = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + predictor) & 0xFF
        out[row * stride:(row + 1) * stride] = line
        previous = line

    return width, height, channels, out


def write_png(path, width, height, channels, pixels):
    colour = 6 if channels == 4 else 2
    stride = width * channels
    raw = bytearray()
    for row in range(height):
        raw.append(0)  # filter: None
        raw += pixels[row * stride:(row + 1) * stride]

    def chunk(kind, body):
        return (struct.pack(">I", len(body)) + kind + body
                + struct.pack(">I", zlib.crc32(kind + body) & 0xFFFFFFFF))

    with open(path, "wb") as handle:
        handle.write(b"\x89PNG\r\n\x1a\n")
        handle.write(chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, colour, 0, 0, 0)))
        handle.write(chunk(b"IDAT", zlib.compress(bytes(raw), 9)))
        handle.write(chunk(b"IEND", b""))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("source")
    parser.add_argument("dest")
    parser.add_argument("--x", type=int, default=0)
    parser.add_argument("--y", type=int, default=0)
    parser.add_argument("--w", type=int, default=0, help="crop width (default: to right edge)")
    parser.add_argument("--h", type=int, default=0, help="crop height (default: to bottom edge)")
    parser.add_argument("--bottom", type=int, help="crop this many px off the bottom edge")
    parser.add_argument("--scale", type=int, default=1, help="nearest-neighbour upscale factor")
    args = parser.parse_args()

    width, height, channels, pixels = read_png(args.source)
    x = max(0, args.x)
    y = max(0, height - args.bottom) if args.bottom else max(0, args.y)
    w = args.w or (width - x)
    h = args.h or (height - y)
    w = min(w, width - x)
    h = min(h, height - y)

    scale = max(1, args.scale)
    out_w, out_h = w * scale, h * scale
    out = bytearray(out_w * out_h * channels)
    for row in range(h):
        source_row = (y + row) * width
        for column in range(w):
            src = (source_row + x + column) * channels
            pixel = pixels[src:src + channels]
            for dy in range(scale):
                target_row = (row * scale + dy) * out_w
                for dx in range(scale):
                    dst = (target_row + column * scale + dx) * channels
                    out[dst:dst + channels] = pixel

    write_png(args.dest, out_w, out_h, channels, out)
    print(f"{args.dest}: {out_w}x{out_h} (from {w}x{h} at {x},{y} of {width}x{height})")


if __name__ == "__main__":
    sys.exit(main())
