# common/

Code shared by every version folder (`neoforge-26.1.2/`, `neoforge-1.21.1/`). It is not a Gradle project of its own:
each version folder adds `common/src/main/java` and `common/src/test/java` to its own source sets, so this code is
compiled into each version's jar and its unit tests run once per version (`gradlew test` runs them all).

## The rule

Code in here must compile, unchanged, against **every** Minecraft version we build. In practice:

- Plain Java is always fine (note parsing, number styles, screen packing, resource kinds).
- No Minecraft or NeoForge type whose name or methods differ between versions (`Identifier` vs `ResourceLocation`,
  the 26.1 transfer API vs `IItemHandler`, renderers, screens, block entity save/load). Those live in the version
  folders, one copy each.

If a change here breaks one version's build, the change belongs in the version folders instead.
