"""Measures how centred note text is in scene j2's screenshots (red text area, white text).

    py -X utf8 tools/measure_centring.py neoforge-26.1.2/run/screenshots

For every j2-*.png: finds the red background sheet (exactly the text area) and the white letters inside it, and prints
the gaps on each side in pixels plus how far the letters sit off centre (positive = right / down). A centred note is
right when both offsets are within 1 pixel. Needs Pillow.
"""
import sys
from pathlib import Path

from PIL import Image


def bbox(img, test):
    w, h = img.size
    px = img.load()
    xs, ys = [], []
    for y in range(h):
        for x in range(w):
            if test(px[x, y]):
                xs.append(x)
                ys.append(y)
    if not xs:
        return None
    return min(xs), min(ys), max(xs), max(ys)


def is_red(p):
    r, g, b = p[:3]
    return r > 120 and g < 90 and b < 90


def is_white(p):
    return min(p[:3]) > 200


def gaps(path):
    """(sheet width, sheet height, left, right, top, bottom) in pixels, or None if the sheet or the text is missing."""
    with Image.open(path) as image:
        img = image.convert("RGB")
    sheet = bbox(img, is_red)
    if sheet is None:
        return None
    sl, st, sr, sb = sheet
    ink = bbox(img.crop((sl, st, sr + 1, sb + 1)), is_white)
    if ink is None:
        return None
    il, it, ir, ib = ink
    width, height = sr - sl + 1, sb - st + 1
    return width, height, il, width - 1 - ir, it, height - 1 - ib


def offsets(path):
    """How far the letters sit off centre, (x, y) in pixels (positive = right / down), or None."""
    found = gaps(path)
    if found is None:
        return None
    _, _, left, right, top, bottom = found
    return (left - right) / 2, (top - bottom) / 2


def measure(path):
    found = gaps(path)
    if found is None:
        return f"{path.name}: no red sheet or no white text found"
    width, height, left, right, top, bottom = found
    x, y = offsets(path)
    return (f"{path.name:42s} sheet {width}x{height}px  gaps L{left} R{right} T{top} B{bottom}  "
            f"off centre x {x:+.1f}px  y {y:+.1f}px")


def main():
    folder = Path(sys.argv[1] if len(sys.argv) > 1 else "neoforge-26.1.2/run/screenshots")
    for path in sorted(folder.glob("j2-*.png")):
        print(measure(path))


if __name__ == "__main__":
    main()
