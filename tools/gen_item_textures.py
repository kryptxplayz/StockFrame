"""Draws StockFrame's 16x16 item textures that are not hand-made, into EVERY version folder.

Run from the repo root with any Python that has Pillow: py -X utf8 tools/gen_item_textures.py

The StockFrame Guide book: a navy cover with a brass spine and corners and a small lit screen on the front (the mod's own
colours: the navy face, the cyan of item amounts, the brass of Note Screens), cream page edges on the right.
Like the textures it draws, this script is All Rights Reserved (see LICENSE-ASSETS), not MIT.
"""
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
FOLDERS = ["neoforge-26.1.2", "neoforge-1.21.1"]

CLEAR = (0, 0, 0, 0)
OUTLINE = (27, 31, 39, 255)
COVER = (34, 48, 66, 255)
COVER_DARK = (24, 34, 48, 255)
BRASS = (176, 141, 74, 255)
BRASS_DARK = (138, 110, 58, 255)
PAGES = (226, 222, 206, 255)
PAGES_SHADE = (190, 184, 164, 255)
SCREEN = (16, 26, 38, 255)
GLOW = (92, 225, 230, 255)
GLOW_DIM = (58, 150, 160, 255)


def guide_book() -> Image.Image:
    img = Image.new("RGBA", (16, 16), CLEAR)
    px = img.load()
    # Cover x 2..13, y 1..14 with a 1-pixel outline.
    for x in range(2, 14):
        for y in range(1, 15):
            edge = x in (2, 13) or y in (1, 14)
            px[x, y] = OUTLINE if edge else COVER
    # Page edges on the right side, under the cover's outline.
    for y in range(2, 14):
        px[13, y] = PAGES if y % 2 else PAGES_SHADE
    px[13, 1] = OUTLINE
    px[13, 14] = OUTLINE
    for y in range(2, 14):
        px[14, y] = OUTLINE
    # Brass spine on the left and a darker cover edge beside it.
    for y in range(2, 14):
        px[3, y] = BRASS if y % 3 else BRASS_DARK
        px[4, y] = COVER_DARK
    # Brass corners on the front.
    for x, y in ((11, 2), (12, 2), (12, 3), (11, 13), (12, 13), (12, 12)):
        px[x, y] = BRASS
    # A small screen with three lines of "text".
    for x in range(6, 12):
        for y in range(4, 10):
            px[x, y] = BRASS_DARK if x in (6, 11) or y in (4, 9) else SCREEN
    for x, y in ((7, 5), (8, 5), (9, 5), (7, 6), (8, 6), (9, 6), (10, 6), (7, 7), (8, 7)):
        px[x, y] = GLOW
    px[10, 5] = GLOW_DIM
    px[9, 7] = GLOW_DIM
    # A title band under the screen.
    for x in range(6, 12):
        px[x, 11] = BRASS_DARK
    return img


def main():
    for folder in FOLDERS:
        out = ROOT / folder / "src/main/resources/assets/stockframe/textures/item/guide_book.png"
        out.parent.mkdir(parents=True, exist_ok=True)
        guide_book().save(out)
        print("wrote", out.relative_to(ROOT))


if __name__ == "__main__":
    main()
