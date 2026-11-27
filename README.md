# StockFrame

Digital wall screens for Minecraft (NeoForge) that link wirelessly to your storage and show what you choose as text
rows with amounts. Built for Potter's FTB Evolution 2 base; planned for public release on CurseForge.

## What it does

- **Display Monitors** link to a storage block with the Monitor Linker and show its contents as rows: name and amount.
  Monitors placed side by side merge into one big screen (up to 16x16); the text sizes itself to fit. Sneak while
  placing and the screen stays on its own (like crouch-placing a chest), so neighbours can show different storage.
- **Pick what shows:** an empty-hand click opens a menu to choose rows, order them, label them and set the number
  style. Nothing picked = everything, largest first. Picks show even at 0, so you can plan before you produce.
- **Colours:** each screen picks a background and a name colour from the 16 dye colours (or Default), with a live
  preview in the menu. Amounts keep their own colours and are shaded darker on light backgrounds so they stay readable.
  Note Screens pick a background and a text colour in the editor; `&` colour codes in the text still win. The
  **casing** (full blocks) and the **bezel** (every screen) take any dye colour too: in the menu's colour tabs, or by
  right-clicking the screen with a dye (front = bezel, other sides = casing; uses one dye).
- **Sign sizes:** Note Screen text is as big as the screen allows by default (Fit, no limit: doorway signs with big
  letters), or capped at Small, Medium, Large or Huge. Centred notes sit in the middle of the screen.
- **Sign styles:** bold, underline, a drop shadow, and the default font or Unifont.
- **In-game guide:** the StockFrame Guide (a book and a Display Monitor) explains every block. With GuideME installed
  it opens as a GuideME guide (and holding G over a StockFrame item jumps to its page); without GuideME it opens the same
  pages in a built-in reader.
- **Flat Monitors** (2-pixel panels) for walls, floors and ceilings.
- **Note Screens** for signs and to-do lists: a title, colours, and a Checklist switch so players just type one item
  per line; click an item in the world to tick it.
- Backlit faces that read in the dark; server-side refresh at most once a second, only sending changes.

## What it can read

| Source | How | 26.1.2 | 1.21.1 |
| --- | --- | --- | --- |
| Items, fluids (mB), energy (FE) | NeoForge's standard storage: chests, drawers, tanks, batteries and the many mods that expose them | yes | yes |
| Items in plain containers without standard storage (e.g. Nautec's crates) | read like a hopper does, through vanilla's container | yes | yes |
| Whole AE2 networks | link any ME block | yes | yes |
| Whole Refined Storage networks (+ network energy) | link any RS block | yes | yes |
| Mekanism chemicals (mB) | chemical tanks and machines | no Mekanism 26.x | yes |
| Ars Nouveau source | Source Jars and source machines | no Ars 26.x | yes |

Every integration is optional: StockFrame loads and works without any of them.

## Versions

| Minecraft | NeoForge | Folder |
| --- | --- | --- |
| 26.1.2 (FTB Evolution 2) | 26.1.2.126 | `neoforge-26.1.2/` |
| 1.21.1 | 21.1.251 | `neoforge-1.21.1/` |

Shared plain-Java code lives in `common/` and is compiled into both.

## License

- **Code: MIT** ([LICENSE](LICENSE)). Use it, learn from it, fork it or port it; keep the copyright notice.
- **Textures: All Rights Reserved** ([LICENSE-ASSETS](LICENSE-ASSETS)), together with the scripts that draw them, and
  so is the logo and banner art in `branding/`.
  Play the mod, run it on servers, put it in modpacks and show it in videos; reusing the art anywhere else needs
  permission.

## Build and check

```powershell
.\gradlew build                         # both jars: neoforge-<mc>/build/libs/stockframe-<version>+<mc>.jar
py -X utf8 tools\check_all.py           # every scene, every without-a-mod boot, a real dedicated server: both versions
```

The check writes `build/check/summary.md` plus each run's log, screenshots and a contact sheet. Details for working on
the code are in `CLAUDE.md`; the plan is [docs/plan-V2.md](docs/plan-V2.md).
