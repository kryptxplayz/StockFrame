"""StockFrame logo: composes the CurseForge project logo from a REAL in-game render. All Rights Reserved (LICENSE-ASSETS).

The render comes from the devshot scene `logo` (26.1.2): a "MAIN STORAGE" Note Screen sign on a Display Monitor that
lists Iron 92,732, Gold 4,210 and Lava 32,000 mB, in front of a magenta concrete wall:

    gradlew :neoforge-26.1.2:runDevshot -Pscene=logo -PwindowSize=1920x1080
    py -X utf8 tools/make_logo.py [shot name, default logo-1-right] [version, default V1]

This script keys out the magenta (sampled from the frame's corners; no StockFrame colour is magenta), crops to the
block, and writes to branding/logo-<version>/:
  - stockframe-block-cutout-<version>.png   the block alone, transparent, full resolution (reused by the banner)
  - stockframe-logo-<version>-a-dark.png    1024x1024 on charcoal
  - stockframe-logo-<version>-b-glow.png    1024x1024 on charcoal with a soft screen-blue glow behind the block
  - stockframe-logo-<version>-c-orange.png  1024x1024 on the KryptxPlayz channel orange
  - logo-preview-<version>.png              each one big, at CurseForge list sizes (108, 64, 40 px) and in a mock
                                            CurseForge search row, to judge how it reads small
Never overwrites a version: pass a new one (V2, V3...).
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SHOTS = ROOT / "neoforge-26.1.2" / "run" / "screenshots"
SIZE = 1024
MARGIN = 0.07          # empty border around the block, as a share of the logo's side
KEY_DISTANCE = 70      # RGB distance from the sampled wall colour that still counts as wall
CHARCOAL = (21, 24, 30)
GLOW = (38, 74, 112)   # close to the Display Monitor's lit navy face, brighter
ORANGE = (255, 92, 32)  # channel orange #FF5C20


def key_out(shot: Image.Image) -> Image.Image:
    """The render with the magenta wall made transparent, cropped to the block."""
    rgb = shot.convert("RGB")
    w, h = rgb.size
    corners = []
    for cx, cy in ((0, 0), (w - 24, 0), (0, h - 24), (w - 24, h - 24)):
        corners += list(rgb.crop((cx, cy, cx + 24, cy + 24)).getdata())
    key = tuple(sorted(c[i] for c in corners)[len(corners) // 2] for i in range(3))
    px = rgb.load()
    alpha = Image.new("L", (w, h), 255)
    ap = alpha.load()
    for y in range(h):
        for x in range(w):
            r, g, b = px[x, y]
            near = (r - key[0]) ** 2 + (g - key[1]) ** 2 + (b - key[2]) ** 2 < KEY_DISTANCE ** 2
            magenta = r > g + 50 and b > g + 40  # the wall in shade still reads as magenta
            if near or magenta:
                ap[x, y] = 0
    out = rgb.convert("RGBA")
    out.putalpha(alpha)
    box = alpha.getbbox()
    print(f"wall colour {key}; block box {box} ({box[2] - box[0]}x{box[3] - box[1]})")
    return out.crop(box)


def fit(block: Image.Image, side: int) -> Image.Image:
    """Scales the block to fit a side x side square, alpha-correct (premultiplied, no dark fringe)."""
    scale = min(side / block.width, side / block.height)
    size = (round(block.width * scale), round(block.height * scale))
    return block.convert("RGBa").resize(size, Image.LANCZOS).convert("RGBA")


def shadow(block: Image.Image) -> Image.Image:
    """A soft drop shadow the size of the block (black, blurred, 45% at most)."""
    a = block.getchannel("A").point(lambda v: v * 0.45)
    layer = Image.new("RGBA", block.size, (0, 0, 0, 0))
    layer.putalpha(a)
    pad = 60
    canvas = Image.new("RGBA", (block.width + 2 * pad, block.height + 2 * pad), (0, 0, 0, 0))
    canvas.paste(layer, (pad, pad))
    return canvas.filter(ImageFilter.GaussianBlur(22)), pad


def radial(size: int, inner: tuple, outer: tuple, radius: float) -> Image.Image:
    """A square that fades from `inner` at the centre to `outer` at `radius` (share of the side) and beyond."""
    img = Image.new("RGB", (size, size), outer)
    px = img.load()
    c = (size - 1) / 2
    rmax = radius * size
    for y in range(size):
        for x in range(size):
            d = ((x - c) ** 2 + (y - c) ** 2) ** 0.5
            t = max(0.0, 1.0 - d / rmax)
            t = t * t * (3 - 2 * t)  # smoothstep
            px[x, y] = tuple(round(outer[i] + (inner[i] - outer[i]) * t) for i in range(3))
    return img


def compose(block: Image.Image, background: Image.Image) -> Image.Image:
    inner = round(SIZE * (1 - 2 * MARGIN))
    b = fit(block, inner)
    logo = background.convert("RGBA")
    s, pad = shadow(b)
    x = (SIZE - b.width) // 2
    y = (SIZE - b.height) // 2
    logo.alpha_composite(s, (x - pad, y - pad + 16))
    logo.alpha_composite(b, (x, y))
    return logo.convert("RGB")


def font(size: int, bold: bool = False) -> ImageFont.ImageFont:
    for name in (("segoeuib.ttf" if bold else "segoeui.ttf"), "arial.ttf"):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            continue
    return ImageFont.load_default()


def small(logo: Image.Image, side: int) -> Image.Image:
    return logo.resize((side, side), Image.LANCZOS)


def preview(logos: dict, out: Path) -> None:
    """One sheet: per variant a row with the logo big, at 108/64/40 px, and a mock CurseForge search row."""
    page_bg, row_bg = (24, 24, 26), (36, 36, 38)
    row_h = 360
    sheet = Image.new("RGB", (1700, 40 + row_h * len(logos)), page_bg)
    d = ImageDraw.Draw(sheet)
    for i, (name, logo) in enumerate(logos.items()):
        top = 30 + i * row_h
        d.text((30, top), name, font=font(22, True), fill=(235, 235, 235))
        sheet.paste(small(logo, 280), (30, top + 40))
        x = 340
        for side in (108, 64, 40):
            sheet.paste(small(logo, side), (x, top + 40))
            d.text((x, top + 50 + side), f"{side} px", font=font(16), fill=(150, 150, 150))
            x += side + 30
        # Mock CurseForge search row (colours and sizes read from Kryptx's screenshot of the list).
        rx, ry = 640, top + 40
        d.rectangle((rx, ry, rx + 1030, ry + 124), fill=row_bg)
        sheet.paste(small(logo, 108), (rx + 8, ry + 8))
        d.text((rx + 130, ry + 12), "StockFrame", font=font(22, True), fill=(240, 240, 240))
        d.text((rx + 262, ry + 16), "by KryptxPlayz", font=font(16), fill=(170, 170, 170))
        d.text((rx + 130, ry + 48), "Wall screens that show what's in your storage: chests, drawers, tanks, "
               "AE2 and RS networks.", font=font(16), fill=(205, 205, 205))
        d.text((rx + 130, ry + 88), "Mods   Storage   Utility & QoL", font=font(15), fill=(190, 190, 190))
    sheet.save(out)


def main() -> None:
    shot_name = sys.argv[1] if len(sys.argv) > 1 else "logo-1-right"
    version = sys.argv[2] if len(sys.argv) > 2 else "V1"
    out = ROOT / "branding" / f"logo-{version}"
    if out.exists():
        raise SystemExit(f"{out} exists: never overwrite a version, pass a new one (V2, V3...)")
    out.mkdir(parents=True)
    block = key_out(Image.open(SHOTS / f"{shot_name}.png"))
    block.save(out / f"stockframe-block-cutout-{version}.png")
    logos = {
        "A  dark": compose(block, Image.new("RGB", (SIZE, SIZE), CHARCOAL)),
        "B  glow": compose(block, radial(SIZE, GLOW, CHARCOAL, 0.62)),
        "C  orange": compose(block, Image.new("RGB", (SIZE, SIZE), ORANGE)),
    }
    for (label, logo), suffix in zip(logos.items(), ("a-dark", "b-glow", "c-orange"), strict=True):
        logo.save(out / f"stockframe-logo-{version}-{suffix}.png")
    preview(logos, out / f"logo-preview-{version}.png")
    print(f"wrote {out}")


if __name__ == "__main__":
    main()
