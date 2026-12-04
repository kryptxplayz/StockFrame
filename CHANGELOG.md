# Changelog

Every StockFrame release, newest first. Each version is tagged in this repository (`v1.0.1`, `v1.0.0`, ...), and the
files are on [CurseForge](https://www.curseforge.com/minecraft/mc-mods/stockframe).

## 1.0.1 (2026-11-29)

- The Monitor Linker now counts as a wrench (suggested by TheVoos). It is in the `c:tools/wrench`, `c:wrenches` and
  `c:tools/wrenches` item tags (plus `forge:tools/wrench` and `forge:wrenches` on Forge 1.20.1), so mods and
  multitools that look for a wrench can use it.
- Linking works as before: right-clicking storage or a screen with the Linker always links.
- Heads-up: a mod that picks up its blocks when you sneak-right-click them with a wrench now does that with the
  Linker too (Applied Energistics 2 works this way). Clearing the Linker is still a sneak-right-click in the air.
- The Linker only counts as a wrench when the server (or your single-player world) runs 1.0.1.

## 1.0.0 (2026-11-28)

First public release.

- Display Monitors that link to your storage and show items, fluids and energy as live text.
- Screens merge into one big display when placed side by side, up to 16 x 16 blocks. Sneak to place one on its own.
- Pick what a screen shows, in your order, with your own labels and number style.
- Colours for the background, names, casing and bezel, including dyeing a screen in the world.
- Flat Monitors for walls, floors and ceilings.
- Note Screens for signs and to-do lists, with sizes, bold, underline, shadow and two fonts.
- Reads whole Applied Energistics 2 and Refined Storage networks, Mekanism chemicals and QIO, Ars Nouveau source,
  GregTech CEu energy and Team Reborn Energy (each where that mod exists for your version).
- In-game guide book, with GuideME support.
- Builds for NeoForge 26.1.2 and 1.21.1, Forge and NeoForge 1.20.1, and Fabric 26.1.2, 1.21.1 and 1.20.1.
