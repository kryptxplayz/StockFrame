# StockFrame roadmap

What's being built, what comes next, and what happens to an idea once you send one. Plans can change: only the
release in progress is being built, and nothing here has a date.

Updated 2026-12-03.

## In progress: 1.1.0

- **Items named by their own data get their own rows.** Apotheosis gems show each gem and purity in its own colour,
  and potions show each effect, instead of one row for the whole item.
- The Forge 1.20.1 file says it's for Minecraft 1.20.1 only. Today it claims to load on any 1.20.x.
- **The source code moves to the standard multiloader layout** (the MultiLoader Template, as JEI, Sodium and the FTB
  mods use): one branch per Minecraft version, each with shared code plus a Fabric and a NeoForge (or Forge) part.
  Nothing changes in game and no extra mod is needed, but a fix lands once per Minecraft version instead of once per
  loader. Suggested in reviews of the source code (2026-12-03).

## Next, after 1.1.0

- **Engineered Computation**, built on the new layout. A screen shows a whole Engineered Computation network, from
  any of its five eras. NeoForge 1.21.1 first. Today a screen linked to one of its drives only sees the storage cells
  plugged into it. Suggested by Akihito_Midas on CurseForge (2026-12-01).

## Later

Wanted, but not scheduled yet.

- **Engineered Computation on Forge 1.20.1.** That version is built from older code, so it needs its own check.
- **Refined Storage on Forge 1.20.1** (Refined Storage 1.12).
- **Framed casings:** use any block as a screen's casing, so screens blend in with the rest of a build. Suggested by
  Potter. A big job: block models work differently on every Minecraft version.

## Being looked at

New ideas wait here while they're checked.

- **A bigger default link range.** Screens reach 64 blocks by default. Server owners can already raise it to 256 with
  `linkRange` in `stockframe-server.toml`.

## Not planned

Nothing yet. An idea that ends up here keeps its reason, so it isn't asked for again without something new.

## Shipped

- **1.0.1:** the Monitor Linker also counts as a wrench, so multitools and mods that look for wrenches accept it.
  Suggested by TheVoos.
- **1.0.0:** the first public release.

## How ideas are handled

Ideas come from CurseForge and Modrinth comments, [GitHub issues](https://github.com/kryptxplayz/StockFrame/issues),
Discord and YouTube. Every one goes through the same steps:

1. **Logged** under "Being looked at", with where it came from.
2. **Checked.** The first question is whether it already works: a screen reads any block that uses your loader's
   standard storage, so many storage mods need no extra code at all. If it does need code, I look at what it would
   take, which versions it can reach, and whether it could break when the other mod updates.
3. **Decided:** Next, Later, or Not planned (with the reason).
4. **Answered** where you asked.
5. **Shipped** ideas move to the Shipped list with their version, and the changelog names who suggested them.

What decides an idea:

- **Does it fit?** StockFrame is screens that show your storage, plus signs and boards.
- **Who does it help?** How many players use the mod or would use the feature.
- **How much work?** One version or all six, and whether every player and server has to update together.
- **How safe is it?** Whether the other mod offers an official way in, or StockFrame would lean on its inner code,
  which can change in any update.

A release that's already being built takes bug fixes, not new features, so a new idea waits for the next one.
