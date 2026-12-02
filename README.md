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
`main` branch may already hold work toward the next version.

## How StockFrame is made

I design StockFrame, decide what goes in, and test every release in game. The code is written with Claude, an AI coding
assistant, under my direction. The full source is here so anyone can check it.

## Source layout

| Folder | What's in it |
| --- | --- |
| `common/` | Plain Java shared by every version (no Minecraft classes), written and tested once |
| `neoforge-26.1.2/`, `neoforge-1.21.1/`, `forge-1.20.1/`, `fabric-1.20.1/`, `fabric-1.21.1/`, `fabric-26.1.2/` | One folder per Minecraft version and loader. Each compiles its own code plus `common/` |
| `tools/` | The scripts that draw the textures and models, and the in-game test runner (`check_all.py`) |
| `docs/` | Design notes and the development log |
| `CLAUDE.md` | The working notes the AI assistant reads: project rules, known pitfalls, build steps |

## Building

Needs JDK 25 (26.1.2), JDK 21 (1.21.1) and JDK 17 (1.20.1). Gradle downloads any it can't find, and the mods StockFrame
integrates with (AE2, Refined Storage, Mekanism and others) come from public Maven repositories. Dev runs that load those
mods into the game use local copies in each folder's `libs-dev/` (not in this repository); building doesn't need them.

```
./gradlew build                     # all six versions and the tests; jars land in each folder's build/libs/
./gradlew :fabric-1.20.1:build      # one version
```

## License

- **Code: MIT** ([LICENSE](LICENSE)). Use it, learn from it, fork it or port it; keep the copyright notice.
- **Textures: All Rights Reserved** ([LICENSE-ASSETS](LICENSE-ASSETS)), together with the scripts that draw them, and
  so is the logo and banner art in `branding/`. Play the mod, run it on servers, put it in modpacks and show it in
  videos; reusing the art anywhere else needs permission.

Made by **KryptxPlayz**.
