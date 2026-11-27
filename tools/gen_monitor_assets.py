"""Generates every screen block's connected-screen assets.

Four blocks share one scheme: display_monitor (full) and flat_monitor (2-pixel panel) with a slate bezel, and
note_screen / flat_note_screen with a brass bezel so note boards read differently at a glance.

For every combination of joined edges (up/down/left/right = 16 masks) it writes a front texture whose bezel is drawn
only on the edges that are NOT joined, a block model using it, each block's blockstate and its item model. It writes
EVERY version folder (VERSIONS below), so the versions cannot drift apart. Run from the repo root with any Python that
has Pillow:

    <python with Pillow> tools/gen_monitor_assets.py

Models: the body is lit normally; the front face is its own element at full light with no shading, so the screen glows
like a backlit panel at night. The screen fill is flat so joined blocks tile without seams. The two versions differ in
only two ways: how an element is made to glow (26.1: vanilla "light_emission"; 1.21.1: NeoForge's "neoforge_data"
block/sky light, since 1.21.1's vanilla models have no light_emission) and how an item gets its model (26.1: an
items/<id>.json definition; 1.21.1: a models/item/<id>.json parent).
"""
import json
from pathlib import Path

from PIL import Image

REPO = Path(__file__).resolve().parent.parent

# version folder -> (keys that make the front element glow, item model style)
VERSIONS = {
    "neoforge-26.1.2": ({"light_emission": 15}, "definition"),
    "neoforge-1.21.1": ({"neoforge_data": {"block_light": 15, "sky_light": 15}}, "parent"),
}

SCREEN = (0x10, 0x1A, 0x26, 255)      # dark navy: reads as a lit panel at full brightness


UP, DOWN, LEFT, RIGHT = 1, 2, 4, 8
FACING_Y = {"north": 0, "east": 90, "south": 180, "west": 270}

# Blockstate rotation (x, y) taking the NORTH-facing base model to each vanilla FrontAndTop orientation.
# Walls: y like the full monitor. Floors (front UP): x=270 turns north to up and leaves the model's top pointing south;
# y then turns south to the wanted top. Ceilings (front DOWN): x=90 turns north to down with the top pointing north.
# (Verified in game: merged floor and ceiling screens show no seams.)
FLAT_ROTATIONS = {
    "north_up": (0, 0), "east_up": (0, 90), "south_up": (0, 180), "west_up": (0, 270),
    "up_south": (270, 0), "up_west": (270, 90), "up_north": (270, 180), "up_east": (270, 270),
    "down_north": (90, 0), "down_east": (90, 90), "down_south": (90, 180), "down_west": (90, 270),
}


# v0.0.28 (Kryptx: casing and bezel "fully customizable" with dyes): the front is no longer one texture. It is a screen
# FACE element (flat navy, glowing) plus up to four thin BEZEL strips on the edges that are not joined, each its own
# element, side by side on the same plane so nothing overlaps. Bezel strips use tint index 1 and full blocks' casing
# tint index 0; the colours come from the block's ScreenLook at render time (client BlockTintSource / BlockColor), and an
# undyed screen gets the original slate / brass back. Strip width = BEZEL model units = 1/32 block, Java's
# ScreenGeometry.BEZEL (halved in v0.0.27). Flat panels have no customizable casing: their sides keep the slate texture.
BEZEL = 0.5
GREY_BOTTOM = 198          # bottom strip shade: 198/255 of the bezel colour (the original slate and brass bottoms)
CASING_TINT = (0x32, 0x39, 0x46)  # LookColors.DEFAULT_CASING: the brightest pixel of the original side texture


def flat(color, size: int = 16) -> Image.Image:
    return Image.new("RGBA", (size, size), color)


def casing_texture(side: Image.Image) -> Image.Image:
    """The original slate side texture as grey, scaled so that tinting it with CASING_TINT gives the original back."""
    def lum(c):
        return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]
    top = lum(CASING_TINT)
    out = Image.new("RGBA", side.size)
    for y in range(side.height):
        for x in range(side.width):
            r, g, b, a = side.getpixel((x, y))
            v = max(0, min(255, round(255 * lum((r, g, b)) / top)))
            out.putpixel((x, y), (v, v, v, a))
    return out


def front_elements(mask: int, z0: float, glow: dict, cull: bool) -> list:
    """The screen face and the bezel strips on the north face at depth z0. Left/right as seen from the front: looking
    at a north face, the viewer's left is +x, so the LEFT strip sits at x 16-BEZEL..16."""
    up, down, left, right = (not mask & UP), (not mask & DOWN), (not mask & LEFT), (not mask & RIGHT)
    y0 = BEZEL if down else 0
    y1 = 16 - BEZEL if up else 16
    x0 = BEZEL if right else 0
    x1 = 16 - BEZEL if left else 16

    def element(frm, to, face):
        if cull:
            face = dict(face, cullface="north")
        return {"from": [frm[0], frm[1], z0], "to": [to[0], to[1], 16], "shade": False, **glow, "faces": {"north": face}}

    bezel = {"texture": "#bezel", "tintindex": 1}
    out = [element((x0, y0), (x1, y1), {"texture": "#face"})]
    if up:
        out.append(element((0, 16 - BEZEL), (16, 16), bezel))
    if down:
        out.append(element((0, 0), (16, BEZEL), {"texture": "#bezel_bottom", "tintindex": 1}))
    if left:
        out.append(element((16 - BEZEL, y0), (16, y1), bezel))
    if right:
        out.append(element((0, y0), (BEZEL, y1), bezel))
    return out


TEXTURES = {
    "particle": "stockframe:block/display_monitor_side",
    "face": "stockframe:block/screen_face",
    "bezel": "stockframe:block/screen_bezel",
    "bezel_bottom": "stockframe:block/screen_bezel_bottom",
}


def full_model(mask: int, glow: dict) -> dict:
    casing = {"texture": "#casing", "tintindex": 0}
    return {
        "parent": "minecraft:block/block",
        "textures": dict(TEXTURES, casing="stockframe:block/display_monitor_casing"),
        "elements": [
            {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
                "down": dict(casing, cullface="down"), "up": dict(casing, cullface="up"),
                "south": dict(casing, cullface="south"), "west": dict(casing, cullface="west"),
                "east": dict(casing, cullface="east")}},
            *front_elements(mask, 0, glow, cull=True),
        ],
    }


def flat_model(mask: int, glow: dict) -> dict:
    side = {"texture": "#side"}
    t = 16 - 2  # the panel occupies z 14..16 (the side it is mounted on)
    return {
        "parent": "minecraft:block/block",
        "textures": dict(TEXTURES, side="stockframe:block/display_monitor_side"),
        "elements": [
            {"from": [0, 0, t], "to": [16, 16, 16], "faces": {
                "down": dict(side), "up": dict(side), "west": dict(side), "east": dict(side),
                "south": dict(side, cullface="south")}},
            *front_elements(mask, t, glow, cull=False),
        ],
    }


def edge_keys(mask: int) -> dict:
    return {
        "down": "true" if mask & DOWN else "false",
        "left": "true" if mask & LEFT else "false",
        "right": "true" if mask & RIGHT else "false",
        "up": "true" if mask & UP else "false",
    }


def variant_key(props: dict) -> str:
    return ",".join(f"{k}={props[k]}" for k in sorted(props))


def write_json(path: Path, data: dict) -> None:
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def write_item_model(root: Path, block: str, style: str, bezel_rgb: int) -> None:
    """26.1: the item's model definition carries constant tints (casing, bezel) = the undyed look. 1.21.1 has no
    data-driven item tints: StockFrameClient registers an ItemColor with the same defaults."""
    model = f"stockframe:block/{block}_0"
    if style == "definition":
        (root / "items").mkdir(parents=True, exist_ok=True)
        rgb = (CASING_TINT[0] << 16) | (CASING_TINT[1] << 8) | CASING_TINT[2]
        tints = [{"type": "minecraft:constant", "value": rgb}, {"type": "minecraft:constant", "value": bezel_rgb}]
        write_json(root / "items" / f"{block}.json", {"model": {"type": "minecraft:model", "model": model, "tints": tints}})
    else:
        (root / "models" / "item").mkdir(parents=True, exist_ok=True)
        write_json(root / "models" / "item" / f"{block}.json", {"parent": model})


def main() -> None:
    for version, (glow, item_style) in VERSIONS.items():
        print(f"== {version}")
        generate(REPO / version / "src" / "main" / "resources" / "assets" / "stockframe", glow, item_style)


def generate(root: Path, glow: dict, item_style: str) -> None:
    textures_dir = root / "textures" / "block"
    models = root / "models" / "block"
    blockstates = root / "blockstates"
    textures_dir.mkdir(parents=True, exist_ok=True)
    models.mkdir(parents=True, exist_ok=True)
    blockstates.mkdir(parents=True, exist_ok=True)

    side = Image.open(textures_dir / "display_monitor_side.png").convert("RGBA")
    casing_texture(side).save(textures_dir / "display_monitor_casing.png")
    flat(SCREEN).save(textures_dir / "screen_face.png")
    flat((255, 255, 255, 255)).save(textures_dir / "screen_bezel.png")
    flat((GREY_BOTTOM, GREY_BOTTOM, GREY_BOTTOM, 255)).save(textures_dir / "screen_bezel_bottom.png")

    families = [
        # block id, default bezel RGB (LookColors.DEFAULT_BEZEL / DEFAULT_NOTE_BEZEL), model builder, is flat
        ("display_monitor", 0x4C566A, full_model, False),
        ("flat_monitor", 0x4C566A, flat_model, True),
        ("note_screen", 0xB08D4A, full_model, False),
        ("flat_note_screen", 0xB08D4A, flat_model, True),
    ]
    for block, bezel_rgb, builder, is_flat in families:
        variants = {}
        for mask in range(16):
            write_json(models / f"{block}_{mask}.json", builder(mask, glow))
            if is_flat:
                for orientation, (x, y) in FLAT_ROTATIONS.items():
                    variant = {"model": f"stockframe:block/{block}_{mask}"}
                    if x:
                        variant["x"] = x
                    if y:
                        variant["y"] = y
                    variants[variant_key(dict(edge_keys(mask), orientation=orientation))] = variant
            else:
                for facing, y in FACING_Y.items():
                    variant = {"model": f"stockframe:block/{block}_{mask}"}
                    if y:
                        variant["y"] = y
                    variants[variant_key(dict(edge_keys(mask), facing=facing))] = variant
        write_json(blockstates / f"{block}.json", {"variants": variants})
        write_item_model(root, block, item_style, bezel_rgb)
        print(f"{block}: 16 models, {len(variants)} blockstate variants, item model")


if __name__ == "__main__":
    main()
