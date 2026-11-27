"""StockFrame banner: the wide header image for the CurseForge description. All Rights Reserved (LICENSE-ASSETS).

Kryptx's pick (2026-11-26): logo C (channel orange) and a wordmark banner to match. Inputs:
  - the block cutout of the chosen logo (branding/logo-V1/stockframe-block-cutout-V1.png, by tools/make_logo.py)
  - the devshot scene `logo` shots banner-1-wordmark and banner-2-tagline: "StockFrame" (bold) and the tagline,
    written in black by the GAME's own font on Note Screens with a magenta dye background.

    gradlew :neoforge-26.1.2:runDevshot -Pscene=logo -PwindowSize=1920x1080
    py -X utf8 tools/make_banner.py [version, default V1]

Only the letter SHAPES are taken from the shots (dark pixels inside the magenta face); this script colours them. Writes
branding/banner-<version>/ (never overwrites a version):
  - stockframe-banner-<version>-a-white.png   1920x480: white name with a dark-orange drop shadow, black tagline
  - stockframe-banner-<version>-b-black.png   1920x480: black name and tagline
  - banner-preview-<version>.png              both at CurseForge description width and at a Discord embed width
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SHOTS = ROOT / "neoforge-26.1.2" / "run" / "screenshots"
CUTOUT = ROOT / "branding" / "logo-V1" / "stockframe-block-cutout-V1.png"
W, H = 1920, 480
ORANGE = (255, 92, 32)     # channel orange #FF5C20, same as logo C
INK = (20, 20, 22)         # near-black letters
SHADOW = (122, 38, 8)      # dark burnt orange: the white name's drop shadow


def letters(shot_name: str) -> Image.Image:
    """The letter shapes (L mask, 255 = letter) from a shot, cropped tight."""
    rgb = Image.open(SHOTS / f"{shot_name}.png").convert("RGB")
    px = rgb.load()
    w, h = rgb.size
    face = Image.new("L", (w, h), 0)
    fp = face.load()
    ink = Image.new("L", (w, h), 0)
    ip = ink.load()
    for y in range(h):
        for x in range(w):
            r, g, b = px[x, y]
            if r > 170 and g < 120 and b > 150:   # the board's bright magenta dye face (the wall is darker)
                fp[x, y] = 255
            if r < 70 and g < 70 and b < 70:      # black letters
                ip[x, y] = 255
    box = face.getbbox()
    mask = ink.crop(box)
    tight = mask.getbbox()
    print(f"{shot_name}: face {box}, letters {tight[2] - tight[0]}x{tight[3] - tight[1]}")
    return mask.crop(tight)


def scaled(mask: Image.Image, width: int) -> Image.Image:
    return mask.resize((width, round(mask.height * width / mask.width)), Image.LANCZOS)


def paint(canvas: Image.Image, mask: Image.Image, colour: tuple, at: tuple) -> None:
    layer = Image.new("RGBA", mask.size, colour + (255,))
    layer.putalpha(mask)
    canvas.alpha_composite(layer, at)


def block_with_shadow(canvas: Image.Image, block: Image.Image, at: tuple) -> None:
    a = block.getchannel("A").point(lambda v: v * 0.45)
    pad = 60
    sh = Image.new("RGBA", (block.width + 2 * pad, block.height + 2 * pad), (0, 0, 0, 0))
    dark = Image.new("RGBA", block.size, (0, 0, 0, 255))
    dark.putalpha(a)
    sh.paste(dark, (pad, pad))
    canvas.alpha_composite(sh.filter(ImageFilter.GaussianBlur(20)), (at[0] - pad, at[1] - pad + 14))
    canvas.alpha_composite(block, at)


def banner(block: Image.Image, name: Image.Image, tagline: Image.Image, white: bool) -> Image.Image:
    canvas = Image.new("RGBA", (W, H), ORANGE + (255,))
    side = H - 2 * 44
    scale = min(side / block.width, side / block.height)
    b = block.convert("RGBa").resize((round(block.width * scale), round(block.height * scale)), Image.LANCZOS)
    b = b.convert("RGBA")
    bx, by = 84, (H - b.height) // 2
    block_with_shadow(canvas, b, (bx, by))

    left = bx + b.width + 70
    text_w = W - left - 96
    n = scaled(name, text_w)
    t = scaled(tagline, text_w)
    gap = 34
    top = (H - (n.height + gap + t.height)) // 2
    if white:
        off = max(4, n.height // 22)
        paint(canvas, n, SHADOW, (left + off, top + off))
        paint(canvas, n, (255, 255, 255), (left, top))
    else:
        paint(canvas, n, INK, (left, top))
    paint(canvas, t, INK, (left, top + n.height + gap))
    return canvas.convert("RGB")


def font(size: int) -> ImageFont.ImageFont:
    try:
        return ImageFont.truetype("segoeui.ttf", size)
    except OSError:
        return ImageFont.load_default()


def preview(banners: dict, out: Path) -> None:
    """Each banner at CurseForge description width (about 880 px) on a dark page, and at Discord embed width (400)."""
    page = Image.new("RGB", (1400, 40 + 360 * len(banners)), (24, 24, 26))
    d = ImageDraw.Draw(page)
    for i, (label, img) in enumerate(banners.items()):
        top = 30 + i * 360
        d.text((30, top), label, font=font(22), fill=(235, 235, 235))
        page.paste(img.resize((880, 220), Image.LANCZOS), (30, top + 40))
        d.text((30, top + 272), "Wall screens that show what's in your storage. Link a screen to a chest, ...",
               font=font(17), fill=(205, 205, 205))
        page.paste(img.resize((400, 100), Image.LANCZOS), (960, top + 40))
        d.text((960, top + 150), "400 px (Discord embed)", font=font(16), fill=(150, 150, 150))
    page.save(out)


def main() -> None:
    version = sys.argv[1] if len(sys.argv) > 1 else "V1"
    out = ROOT / "branding" / f"banner-{version}"
    if out.exists():
        raise SystemExit(f"{out} exists: never overwrite a version, pass a new one (V2, V3...)")
    block = Image.open(CUTOUT).convert("RGBA")
    name = letters("banner-1-wordmark")
    tagline = letters("banner-2-tagline")
    out.mkdir(parents=True)
    banners = {
        "A  white name": banner(block, name, tagline, white=True),
        "B  black name": banner(block, name, tagline, white=False),
    }
    for (label, img), suffix in zip(banners.items(), ("a-white", "b-black"), strict=True):
        img.save(out / f"stockframe-banner-{version}-{suffix}.png")
    preview(banners, out / f"banner-preview-{version}.png")
    print(f"wrote {out}")


if __name__ == "__main__":
    main()
