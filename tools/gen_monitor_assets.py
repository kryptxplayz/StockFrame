"""Generates every screen block's textures, models, blockstates and item models.

Four blocks share one scheme: display_monitor (full block) and flat_monitor (1-pixel panel) with a slate bezel, and
note_screen / flat_note_screen with a brass bezel so note boards read differently at a glance.

For every combination of joined edges (up/down/left/right = 16 masks) it writes a block model whose frame and casing
edges appear only where the screen is NOT joined, each block's blockstate and its item model. It writes EVERY Minecraft
version and loader (VERSIONS below; tools/layout.py finds each version's checkout and puts a file both loaders share in
common/), so the versions cannot drift apart. Run from the repo root with any Python that has Pillow:

    <python with Pillow> tools/gen_monitor_assets.py

The look (v0.0.32, scene v1):

* Screen face: its own element at full light with no shading, so the screen glows like a backlit panel at night. Flat
  fill, so joined blocks tile without seams.
* Frame: the bezel stands LIP in front of the face, so the screen sits IN a frame. Each strip is two elements with the
  same bounds: its front face glows like the screen (the frame stays visible at night), its inner and outer edges are
  shaded and lit normally (they read as depth by day).
* Casing (full blocks): smooth, with one crisp edge (a dark line and a light rim) that is left out where a screen is
  joined, so a wall of screens reads as one unit from the top, sides and back. Vents only on the back.
* Flat panels: their edges take the bezel colour.

The versions differ in only two ways: how an element is made to glow (26.1: vanilla "light_emission"; 1.21.1:
NeoForge's "neoforge_data" and Forge 1.20.1's "forge_data" block/sky light, since their vanilla models have no
light_emission) and how an item gets its model (26.1: an items/<id>.json definition; 1.21.1 and 1.20.1: a
models/item/<id>.json parent).
"""
import json
import tempfile
from pathlib import Path

from PIL import Image

import layout

# (Minecraft version, loader folder) -> (keys that make an element glow, item model style)
VERSIONS = {
    ("26.1.2", "neoforge"): ({"light_emission": 15}, "definition"),
    ("1.21.1", "neoforge"): ({"neoforge_data": {"block_light": 15, "sky_light": 15}}, "parent"),
    ("1.20.1", "forge"): ({"forge_data": {"block_light": 15, "sky_light": 15}}, "parent"),
    # Fabric 1.20.1 and 1.21.1 models have no per-element light (vanilla adds it in 1.21.2): the screen renderer draws
    # the face and frame full-bright.
    ("1.20.1", "fabric"): ({}, "parent"),
    ("1.21.1", "fabric"): ({}, "parent"),
    # Vanilla 26.1 models glow per element, so Fabric 26.1.2 uses the same models as NeoForge 26.1.2.
    ("26.1.2", "fabric"): ({"light_emission": 15}, "definition"),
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

# Colours come from the block's ScreenLook at render time (client BlockTintSource / BlockColor): tint index 0 = casing
# (full blocks), 1 = bezel; an undyed screen gets slate / brass. Strip width = BEZEL model units = 1/32 block, Java's
# ScreenGeometry.BEZEL (halved in v0.0.27).
BEZEL = 0.5
LIP = 0.5                  # how far the frame stands in front of the face, model units (1/32 block)
SEAL = 0.005               # the lip's outer sides overlap the front by this much (see front_elements)
FLAT_THICKNESS = 1         # flat panels, model units = Java's FlatMonitorBlock.THICKNESS (2 until v0.0.34)
GREY_BOTTOM = 198          # bottom strip shade: 198/255 of the bezel colour (the original slate and brass bottoms)
CASING_TINT = (0x32, 0x39, 0x46)  # LookColors.DEFAULT_CASING
E_TOP, E_BOTTOM, E_LEFT, E_RIGHT = 1, 2, 4, 8   # texture-space edges of a casing face that get the edge line


def flat(color, size: int = 16) -> Image.Image:
    return Image.new("RGBA", (size, size), color)


def casing_texture(edges: int, vents: bool) -> Image.Image:
    """A grey casing face (tinted by the casing colour): flat, with a dark outer line and a light rim on each edge in
    `edges` and none on the others, so joined neighbours run together. With vents: a three-slot grille (the back)."""
    base, rim, line, slot, sill = 214, 246, 118, 92, 236
    img = Image.new("RGBA", (16, 16), (base, base, base, 255))
    px = img.load()

    def put(x, y, v):
        px[x, y] = (v, v, v, 255)

    if vents:
        for y in (5, 8, 11):
            for x in range(4, 12):
                put(x, y, slot)
                put(x, y + 1, sill)
    for value, inset in ((rim, 1), (line, 0)):       # rims first, then lines, so lines win at the corners
        for i in range(16):
            if edges & E_TOP:
                put(i, inset, value)
            if edges & E_BOTTOM:
                put(i, 15 - inset, value)
            if edges & E_LEFT:
                put(inset, i, value)
            if edges & E_RIGHT:
                put(15 - inset, i, value)
    return img


def casing_edges(mask: int) -> dict:
    """Which texture edges of each casing face get the edge line, for a north-facing model with joins `mask`. Texture
    orientation per face is vanilla's default UVs: up u=x v=z (v=0 front); down u=x v=16-z (v=0 back); south u=x;
    west u=z (u=0 front); east u=16-z (u=0 back). The viewer's RIGHT (from the front) is west (x=0), LEFT is east."""
    jl, jr, ju, jd = bool(mask & LEFT), bool(mask & RIGHT), bool(mask & UP), bool(mask & DOWN)
    sides = (0 if jr else E_LEFT) | (0 if jl else E_RIGHT)       # u=0 is west on up, down and south
    vertical = (0 if ju else E_TOP) | (0 if jd else E_BOTTOM)
    return {
        "up": E_TOP | E_BOTTOM | sides,
        "down": E_TOP | E_BOTTOM | sides,
        "south": sides | vertical,
        "west": E_LEFT | E_RIGHT | vertical,
        "east": E_LEFT | E_RIGHT | vertical,
    }


def front_elements(mask: int, z0: float, glow: dict, cull: bool) -> list:
    """The glowing screen face on the north side at depth z0, inside the frame, and the frame on each edge that is not
    joined: a LIP-deep strip in front of the face (z0 - LIP .. z0). Left/right as seen from the front: looking at a
    north face, the viewer's left is +x, so the LEFT strip sits at x 16-BEZEL..16."""
    up, down, left, right = (not mask & UP), (not mask & DOWN), (not mask & LEFT), (not mask & RIGHT)
    y0 = BEZEL if down else 0
    y1 = 16 - BEZEL if up else 16
    x0 = BEZEL if right else 0
    x1 = 16 - BEZEL if left else 16
    face = {"texture": "#face"}
    if cull:
        face["cullface"] = "north"
    out = [{"from": [x0, y0, z0], "to": [x1, y1, 16], "shade": False, **glow, "faces": {"north": face}}]

    bezel = {"texture": "#bezel", "tintindex": 1}
    bottom = {"texture": "#bezel_bottom", "tintindex": 1}

    # WATERTIGHT (with a shader pack a dashed crack of sky showed along the bezel). Two faces that
    # share an edge must share BOTH its corners: where one face's edge ran past a corner of the other (a "T-junction"),
    # rounding opened hairline gaps that a shader pack's per-frame jitter made visible. So: each outer side of the lip is
    # ONE face over the block's whole side (it meets the casing's or panel's side face corner to corner), each inner side
    # spans exactly the screen face's edge, and the top and bottom fronts are cut where the side strips meet them.
    def front(frm, to, texture):
        """A front (glowing) face of the frame, LIP in front of the screen face."""
        texture = dict(texture, cullface="north") if cull else texture
        out.append({"from": [frm[0], frm[1], z0 - LIP], "to": [to[0], to[1], z0], "shade": False, **glow,
                    "faces": {"north": texture}})

    def sides(frm, to, faces, outer=False):
        """Shaded side faces of the frame's lip. An OUTER side reaches SEAL past the front: the front faces are cut where
        the side strips meet them (so their corners sit inside the outer side's front edge), and the overlap closes the
        hairline that would otherwise open along that corner edge. Invisible: 1/3200 of a block."""
        front_z = z0 - LIP - (SEAL if outer else 0)
        out.append({"from": [frm[0], frm[1], front_z], "to": [to[0], to[1], z0],
                    "faces": {s: dict(bezel, uv=lip_uv(s, frm, to)) for s in faces}})

    def lip_uv(side, frm, to):
        """Explicit UVs inside the texture. Left to Minecraft, a side face's UV follows its z, and on a full block the lip
        sits at z -0.5..0: a NEGATIVE u (or v) samples outside the sprite, into the atlas's transparent padding. Without
        shaders that hid in a sub-pixel sliver; shader packs discard transparent pixels, so the sky showed through as a
        dashed crack along the bezel."""
        depth = LIP
        if side in ("west", "east"):
            return [0, 16 - to[1], depth, 16 - frm[1]]
        return [frm[0], 0, to[0], depth]

    def cuts(lo, hi):
        """0..16 cut at lo and hi (where the side strips are), empty pieces dropped."""
        points = [0, lo, hi, 16]
        return [(a, b) for a, b in zip(points, points[1:]) if b > a]

    if up:
        for a, b in cuts(x0, x1):
            front((a, 16 - BEZEL), (b, 16), bezel)
        sides((0, 16 - BEZEL), (16, 16), ["up"], outer=True)
        sides((x0, 16 - BEZEL), (x1, 16), ["down"])   # inner
    if down:
        for a, b in cuts(x0, x1):
            front((a, 0), (b, BEZEL), bottom)
        sides((0, 0), (16, BEZEL), ["down"], outer=True)
        sides((x0, 0), (x1, BEZEL), ["up"])
    if left:
        front((16 - BEZEL, y0), (16, y1), bezel)
        sides((16 - BEZEL, 0), (16, 16), ["east"], outer=True)  # the whole side, corners included
        sides((16 - BEZEL, y0), (16, y1), ["west"])   # inner
    if right:
        front((0, y0), (BEZEL, y1), bezel)
        sides((0, 0), (BEZEL, 16), ["west"], outer=True)
        sides((0, y0), (BEZEL, y1), ["east"])
    return out


TEXTURES = {
    "particle": "stockframe:block/display_monitor_side",
    "face": "stockframe:block/screen_face",
    "bezel": "stockframe:block/screen_bezel",
    "bezel_bottom": "stockframe:block/screen_bezel_bottom",
}


def full_model(mask: int, glow: dict) -> dict:
    edges = casing_edges(mask)
    textures = dict(TEXTURES)
    for face, e in edges.items():
        textures[f"c_{face}"] = f"stockframe:block/casing{'_back' if face == 'south' else ''}_e{e}"
    casing = {face: {"texture": f"#c_{face}", "tintindex": 0, "cullface": face} for face in edges}
    return {
        "parent": "minecraft:block/block",
        "textures": textures,
        "elements": [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": casing}, *front_elements(mask, 0, glow, cull=True)],
    }


def flat_model(mask: int, glow: dict) -> dict:
    t = 16 - FLAT_THICKNESS  # the panel occupies the side it is mounted on (z 15..16)
    edge = {"texture": "#edge", "tintindex": 1}
    faces = {"south": {"texture": "#side", "cullface": "south"}}
    # Edges toward a joined neighbour are inside the screen: left out.
    if not mask & UP:
        faces["up"] = edge
    if not mask & DOWN:
        faces["down"] = edge
    if not mask & RIGHT:
        faces["west"] = edge
    if not mask & LEFT:
        faces["east"] = edge
    return {
        "parent": "minecraft:block/block",
        "textures": dict(TEXTURES, side="stockframe:block/display_monitor_side", edge="stockframe:block/screen_edge"),
        "elements": [{"from": [0, 0, t], "to": [16, 16, 16], "faces": faces}, *front_elements(mask, t, glow, cull=False)],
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
    for mc in layout.VERSIONS:
        files = {}
        for loader in layout.VERSIONS[mc][1]:
            glow, item_style = VERSIONS[(mc, loader)]
            print(f"== {mc} {loader}")
            # Generate into a scratch folder, then layout.place() writes each file where it belongs.
            with tempfile.TemporaryDirectory() as scratch:
                generate(Path(scratch) / "assets" / "stockframe", glow, item_style)
                files[loader] = {p.relative_to(scratch).as_posix(): p.read_bytes()
                                 for p in Path(scratch).rglob("*") if p.is_file()}
        print(f"Minecraft {mc}: {layout.place(mc, files)} files changed")


def generate(root: Path, glow: dict, item_style: str) -> None:
    textures_dir = root / "textures" / "block"
    models = root / "models" / "block"
    blockstates = root / "blockstates"
    textures_dir.mkdir(parents=True, exist_ok=True)
    models.mkdir(parents=True, exist_ok=True)
    blockstates.mkdir(parents=True, exist_ok=True)

    flat(SCREEN).save(textures_dir / "screen_face.png")
    flat((255, 255, 255, 255)).save(textures_dir / "screen_bezel.png")
    flat((GREY_BOTTOM, GREY_BOTTOM, GREY_BOTTOM, 255)).save(textures_dir / "screen_bezel_bottom.png")
    flat((255, 255, 255, 255)).save(textures_dir / "screen_edge.png")
    for edges in range(16):
        casing_texture(edges, vents=False).save(textures_dir / f"casing_e{edges}.png")
        casing_texture(edges, vents=True).save(textures_dir / f"casing_back_e{edges}.png")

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
