# common/

Code and assets that both loaders of this Minecraft version share, laid out as in the MultiLoader Template. It is a
Gradle project of its own, compiled against plain Minecraft with no loader at all, so a build fails if code in here
names a NeoForge, Forge or Fabric class. It ships no jar of its own:
each loader project (`neoforge/` or `forge/`, and `fabric/`) compiles these sources and resources into its own jar.

| Folder | What's in it |
| --- | --- |
| `src/main/` | Mod code and assets shipped in both jars: blocks, screens, notes, storage reading, registration, textures, models, the guide pages |
| `src/test/` | Unit tests, run here once (`gradlew :common:test`) |
| `src/devtools/` | The in-game test scenes both loaders share (dev runs only, never shipped; each loader compiles them into its dev runs) |

## Reaching the loader

Code in here may use Minecraft's own classes and nothing else. What each loader does its own way goes through
`platform.Services`:

- `Services.PLATFORM` (`PlatformHelper`): is a mod installed, sending packets, fluid names, the server config values,
  reading a block's standard item, fluid and energy storage, Mekanism's chemical registries, and making the Monitor
  Linker.
- `Services.REGISTRATION` (`RegistrationHelper`): registering blocks, items, the block entity and the creative tab.
  `ModRegistry` (here) declares them all once.

Each loader has one class for each (`ForgePlatformHelper`, `FabricPlatformHelper` and so on), named in its
`META-INF/services` files, where Java's ServiceLoader finds it. The loaders' own entry points (`StockFrameForge`,
`StockFrameFabric`), networking (`ModNetwork`), config files, renderer and optional integrations stay in the loader
folders.

If a change here needs a loader's API, add a method to one of the two interfaces and implement it in every loader.
