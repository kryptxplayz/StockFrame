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

# (bezel, bezel bottom) per family
SLATE = ((0x4C, 0x56, 0x6A, 255), (0x3B, 0x42, 0x52, 255))
BRASS = ((0xB0, 0x8D, 0x4A, 255), (0x8A, 0x6E, 0x3A, 255))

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


# Front textures are 32x32 so the bezel can be 1 of 32 pixels: half a vanilla pixel (Kryptx, 2026-11-27: the 1/16 bezel
# was "a bit thick", halved). Java's ScreenGeometry.BEZEL (1/32 block) must match. The face is a flat colour, so the
# finer pixels never look out of place next to 16x16 blocks.
FRONT = 32


def front_texture(mask: int, colors) -> Image.Image:
    """Bezel on every edge that is not joined. Left/right are as seen from the front of the screen."""
    bezel, bezel_bottom = colors
    img = Image.new("RGBA", (FRONT, FRONT), SCREEN)
    last = FRONT - 1
    for i in range(FRONT):
        if not mask & UP:
            img.putpixel((i, 0), bezel)
        if not mask & DOWN:
            img.putpixel((i, last), bezel_bottom)
        if not mask & LEFT:
            img.putpixel((0, i), bezel)
        if not mask & RIGHT:
            img.putpixel((last, i), bezel)
    return img


def textures(front: str) -> dict:
    return {
        "particle": "stockframe:block/display_monitor_side",
        "side": "stockframe:block/display_monitor_side",
        "front": front,
    }


def full_model(front: str, glow: dict) -> dict:
    side = {"texture": "#side"}
    return {
        "parent": "minecraft:block/block",
        "textures": textures(front),
        "elements": [
            {"from": [0, 0, 0], "to": [16, 16, 16], "faces": {
                "down": dict(side, cullface="down"), "up": dict(side, cullface="up"),
                "south": dict(side, cullface="south"), "west": dict(side, cullface="west"),
                "east": dict(side, cullface="east")}},
            {"from": [0, 0, 0], "to": [16, 16, 16], "shade": False, **glow,
             "faces": {"north": {"texture": "#front", "cullface": "north"}}},
        ],
    }


def flat_model(front: str, glow: dict) -> dict:
    side = {"texture": "#side"}
    t = 16 - 2  # the panel occupies z 14..16 (the side it is mounted on)
    return {
        "parent": "minecraft:block/block",
        "textures": textures(front),
        "elements": [
            {"from": [0, 0, t], "to": [16, 16, 16], "faces": {
                "down": dict(side), "up": dict(side), "west": dict(side), "east": dict(side),
                "south": dict(side, cullface="south")}},
            {"from": [0, 0, t], "to": [16, 16, 16], "shade": False, **glow,
             "faces": {"north": {"texture": "#front"}}},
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


def write_item_model(root: Path, block: str, style: str) -> None:
    model = f"stockframe:block/{block}_0"
    if style == "definition":
        (root / "items").mkdir(parents=True, exist_ok=True)
        write_json(root / "items" / f"{block}.json", {"model": {"type": "minecraft:model", "model": model}})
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

    families = [
        # block id, front texture prefix, bezel colours, model builder, is flat
        ("display_monitor", "display_monitor_front", SLATE, full_model, False),
        ("flat_monitor", "display_monitor_front", SLATE, flat_model, True),
        ("note_screen", "note_screen_front", BRASS, full_model, False),
        ("flat_note_screen", "note_screen_front", BRASS, flat_model, True),
    ]
    written_textures = set()
    for block, front_prefix, colors, builder, flat in families:
        variants = {}
        for mask in range(16):
            if front_prefix not in written_textures:
                front_texture(mask, colors).save(textures_dir / f"{front_prefix}_{mask}.png")
            write_json(models / f"{block}_{mask}.json", builder(f"stockframe:block/{front_prefix}_{mask}", glow))
            if flat:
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
        written_textures.add(front_prefix)
        write_json(blockstates / f"{block}.json", {"variants": variants})
        write_item_model(root, block, item_style)
        print(f"{block}: 16 models, {len(variants)} blockstate variants, item model")


if __name__ == "__main__":
    main()
