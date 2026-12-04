# common/

Code and assets that both loaders of this Minecraft version share. It is not a Gradle project of its own: each loader
project (`neoforge/` or `forge/`, and `fabric/`) adds the folders below to its own source sets, so everything here is
compiled into both jars and the tests run once per loader (`gradlew test` runs them all).

| Folder | What's in it |
| --- | --- |
| `src/main/` | Mod code and assets shipped in both jars: blocks, screens, notes, storage snapshots, textures, models, the guide pages |
| `src/test/` | Unit tests, run against both loaders |
| `src/devtools/` | The in-game test scenes both loaders share (dev runs only, never shipped) |

## The rule

Code in here must compile, unchanged, against both loaders. It may use Minecraft's own classes, but nothing that only
one loader has: no NeoForge or Forge events, capabilities or registries, and no Fabric API. A class that needs one
loader's API lives in each loader folder under the same name (`ModRegistry`, `ModNetwork`, `Config`,
`StorageReader` and a few more), so the code here can call it on either loader.

If a change here breaks one loader's build, the part that differs belongs in the loader folders.
