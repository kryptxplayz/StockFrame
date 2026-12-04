# StockFrame

Wall screens for Minecraft that show what's in your storage. Link a screen to a chest, a drawer controller, a tank or
a whole storage network, pick what it shows, and read your stock from across the room. Plus signs and to-do boards for
the rest of your base.

**Download:** [StockFrame on CurseForge](https://www.curseforge.com/minecraft/mc-mods/stockframe)

**How to use it:** the [StockFrame wiki](https://github.com/kryptxplayz/StockFrame/wiki) has every page of the in-game
guide.

This repository holds StockFrame's source code and its issue tracker.

## Report a bug

1. Check the [open issues](../../issues) first: someone may have reported it already.
2. Open a **new issue** and pick **Bug report**. The form asks for everything needed to find the problem:
   - your StockFrame version, Minecraft version and loader (NeoForge, Forge or Fabric)
   - the modpack you play (or your mod list)
   - what happened, what you expected, and the steps to make it happen again
3. Attach your log. Upload `logs/latest.log` (or the crash report from `crash-reports/`) to
   [mclo.gs](https://mclo.gs) and paste the link into the form.

## Suggest an idea

Check the [roadmap](ROADMAP.md) first: it lists what's planned and every idea already looked at. Then open a new issue
and pick **Feature request**.

## Versions

| Minecraft | Loader | Needs |
| --- | --- | --- |
| 26.1.2 | NeoForge 26.1.2.126 or newer | Nothing else |
| 26.1.2 | Fabric Loader 0.18.4 or newer | Fabric API |
| 1.21.1 | NeoForge 21.1.251 or newer | Nothing else |
| 1.21.1 | Fabric Loader 0.15.11 or newer | Fabric API |
| 1.20.1 | Forge 47 or newer, or NeoForge for 1.20.1 (same file) | Nothing else |
| 1.20.1 | Fabric Loader 0.14.21 or newer | Fabric API |

Every release is tagged here (`v1.0.0`, `v1.0.1`, ...), so you can read exactly the code inside the jar you run. The
`main` branch may already hold work toward the next version. What changed in each release: [CHANGELOG.md](CHANGELOG.md).

## How StockFrame is made

I design StockFrame, decide what goes in, and test every release in game. The code is written with Claude, an AI coding
assistant, under my direction. The full source is here so anyone can check it.

## Source layout

Each Minecraft version has its own branch, laid out the same way: `main` builds 26.1.2, and
[`1.21.1`](https://github.com/kryptxplayz/StockFrame/tree/1.21.1) and
[`1.20.1`](https://github.com/kryptxplayz/StockFrame/tree/1.20.1) build the older versions.

| Folder | What's in it |
| --- | --- |
| `common/` | Everything both loaders share, built against plain Minecraft: most of the code, the textures and models, the recipes, the guide pages, the tests ([more](common/README.md)) |
| `neoforge/` | The NeoForge jar: the parts NeoForge does its own way (its entry point, registration, networking, config, storage reading) and the NeoForge-only integrations. On the 1.20.1 branch this is `forge/` |
| `fabric/` | The Fabric jar: the same parts for Fabric |
| `tools/` | The scripts that draw the textures and models, the wiki generator, and the in-game test runner (`check_all.py`), for every Minecraft version (main only) |
| `branding/` | The logo and banner (main only) |

## Building

Needs JDK 25 on `main` (JDK 21 on the 1.21.1 branch, JDK 17 on 1.20.1). Gradle downloads it if it can't find it, and the
mods StockFrame integrates with (AE2, Refined Storage, Mekanism and others) come from public Maven repositories. Dev runs
that load those mods into the game use local copies in each loader's `libs-dev/` (not in this repository); building
doesn't need them.

```
./gradlew build             # both mod jars and the tests; jars land in neoforge/build/libs/ and fabric/build/libs/
./gradlew :fabric:build     # one loader
```

## License

- **Code: MIT** ([LICENSE](LICENSE)). Use it, learn from it, fork it or port it; keep the copyright notice.
- **Textures: All Rights Reserved** ([LICENSE-ASSETS](LICENSE-ASSETS)), together with the scripts that draw them, and
  so is the logo and banner art in `branding/`. Play the mod, run it on servers, put it in modpacks and show it in
  videos; reusing the art anywhere else needs permission.

Made by **KryptxPlayz**.
