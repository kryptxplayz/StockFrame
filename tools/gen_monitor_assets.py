"""Generates the Display Monitor's connected-screen assets.

For every combination of joined edges (up/down/left/right = 16 masks) it writes a front texture whose bezel is drawn
only on the edges that are NOT joined, a block model using it, and the blockstate covering all 4 facings x 16 masks.
Run from the repo root with any Python that has Pillow:

    <python with Pillow> tools/gen_monitor_assets.py

Model: two elements. The body (5 faces, side texture) is lit normally. The front face is its own element with
light_emission 15 and no shading, so the screen glows like a backlit panel at night. The screen fill is flat so joined
blocks tile without seams.
"""
import json
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent / "src" / "main" / "resources" / "assets" / "stockframe"
TEXTURES = ROOT / "textures" / "block"
MODELS = ROOT / "models" / "block"
BLOCKSTATES = ROOT / "blockstates"

SCREEN = (0x10, 0x1A, 0x26, 255)      # dark navy: reads as a lit panel at full brightness
BEZEL = (0x4C, 0x56, 0x6A, 255)
BEZEL_BOTTOM = (0x3B, 0x42, 0x52, 255)

UP, DOWN, LEFT, RIGHT = 1, 2, 4, 8
FACING_Y = {"north": 0, "east": 90, "south": 180, "west": 270}


def front_texture(mask: int) -> Image.Image:
    """Bezel on every edge that is not joined. Left/right are as seen from the front of the monitor."""
    img = Image.new("RGBA", (16, 16), SCREEN)
    for i in range(16):
        if not mask & UP:
            img.putpixel((i, 0), BEZEL)
        if not mask & DOWN:
            img.putpixel((i, 15), BEZEL_BOTTOM)
        if not mask & LEFT:
            img.putpixel((0, i), BEZEL)
        if not mask & RIGHT:
            img.putpixel((15, i), BEZEL)
    return img


def model(mask: int) -> dict:
    side = {"texture": "#side"}
    return {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": "stockframe:block/display_monitor_side",
            "side": "stockframe:block/display_monitor_side",
            "front": f"stockframe:block/display_monitor_front_{mask}",
        },
        "elements": [
            {
                "from": [0, 0, 0],
                "to": [16, 16, 16],
                "faces": {
                    "down": dict(side, cullface="down"),
                    "up": dict(side, cullface="up"),
                    "south": dict(side, cullface="south"),
                    "west": dict(side, cullface="west"),
                    "east": dict(side, cullface="east"),
                },
            },
            {
                "from": [0, 0, 0],
                "to": [16, 16, 16],
                "shade": False,
                "light_emission": 15,
                "faces": {"north": {"texture": "#front", "cullface": "north"}},
            },
        ],
    }


def main() -> None:
    TEXTURES.mkdir(parents=True, exist_ok=True)
    MODELS.mkdir(parents=True, exist_ok=True)
    BLOCKSTATES.mkdir(parents=True, exist_ok=True)

    for mask in range(16):
        front_texture(mask).save(TEXTURES / f"display_monitor_front_{mask}.png")
        (MODELS / f"display_monitor_{mask}.json").write_text(json.dumps(model(mask), indent=2) + "\n", encoding="utf-8")

    variants = {}
    for facing, y in FACING_Y.items():
        for mask in range(16):
            key = ",".join([
                f"down={'true' if mask & DOWN else 'false'}",
                f"facing={facing}",
                f"left={'true' if mask & LEFT else 'false'}",
                f"right={'true' if mask & RIGHT else 'false'}",
                f"up={'true' if mask & UP else 'false'}",
            ])
            variant = {"model": f"stockframe:block/display_monitor_{mask}"}
            if y:
                variant["y"] = y
            variants[key] = variant
    (BLOCKSTATES / "display_monitor.json").write_text(
        json.dumps({"variants": variants}, indent=2) + "\n", encoding="utf-8")
    print(f"wrote 16 textures, 16 models, blockstate with {len(variants)} variants")

    # ---- Flat Monitor: a 2-pixel panel. Base model faces NORTH with the panel on the block's south side.
    for mask in range(16):
        (MODELS / f"flat_monitor_{mask}.json").write_text(json.dumps(flat_model(mask), indent=2) + "\n", encoding="utf-8")
    flat_variants = {}
    for orientation, (x, y) in FLAT_ROTATIONS.items():
        for mask in range(16):
            key = ",".join([
                f"down={'true' if mask & DOWN else 'false'}",
                f"left={'true' if mask & LEFT else 'false'}",
                f"orientation={orientation}",
                f"right={'true' if mask & RIGHT else 'false'}",
                f"up={'true' if mask & UP else 'false'}",
            ])
            variant = {"model": f"stockframe:block/flat_monitor_{mask}"}
            if x:
                variant["x"] = x
            if y:
                variant["y"] = y
            flat_variants[key] = variant
    (BLOCKSTATES / "flat_monitor.json").write_text(
        json.dumps({"variants": flat_variants}, indent=2) + "\n", encoding="utf-8")
    print(f"wrote 16 flat models, flat blockstate with {len(flat_variants)} variants")


# Blockstate rotation (x, y) taking the NORTH-facing base model to each vanilla FrontAndTop orientation.
# Walls: y like the full monitor. Floors (front UP): x=270 turns north to up and leaves the model's top pointing south;
# y then turns south to the wanted top. Ceilings (front DOWN): x=90 turns north to down with the top pointing north.
FLAT_ROTATIONS = {
    "north_up": (0, 0), "east_up": (0, 90), "south_up": (0, 180), "west_up": (0, 270),
    "up_south": (270, 0), "up_west": (270, 90), "up_north": (270, 180), "up_east": (270, 270),
    "down_north": (90, 0), "down_east": (90, 90), "down_south": (90, 180), "down_west": (90, 270),
}


def flat_model(mask: int) -> dict:
    side = {"texture": "#side"}
    t = 16 - 2  # the panel occupies z 14..16 (the side it is mounted on)
    return {
        "parent": "minecraft:block/block",
        "textures": {
            "particle": "stockframe:block/display_monitor_side",
            "side": "stockframe:block/display_monitor_side",
            "front": f"stockframe:block/display_monitor_front_{mask}",
        },
        "elements": [
            {
                "from": [0, 0, t],
                "to": [16, 16, 16],
                "faces": {
                    "down": dict(side), "up": dict(side), "west": dict(side), "east": dict(side),
                    "south": dict(side, cullface="south"),
                },
            },
            {
                "from": [0, 0, t],
                "to": [16, 16, 16],
                "shade": False,
                "light_emission": 15,
                "faces": {"north": {"texture": "#front"}},
            },
        ],
    }


if __name__ == "__main__":
    main()
