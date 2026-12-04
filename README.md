# StockFrame for Minecraft 1.20.1

This branch builds StockFrame for Minecraft 1.20.1, for Forge and Fabric. Each Minecraft version has its own branch.
The project page, downloads, roadmap, changelog and issue tracker are on the
[main branch](https://github.com/kryptxplayz/StockFrame), together with the tools that draw the textures and models and
the in-game test runner.

## Source layout

| Folder | What's in it |
| --- | --- |
| `common/` | Everything both loaders share: most of the code, the textures and models, the recipes, the guide pages, the tests |
| `forge/` | The Forge jar: Forge's own code (registration, networking, config, storage reading) and the Forge-only integrations |
| `fabric/` | The Fabric jar: the same parts for Fabric |

Both loaders compile `common/` into their own jar (see [common/README.md](common/README.md)).

## Building

Needs JDK 17. Gradle downloads it if it can't find it, and the mods StockFrame integrates with come from public Maven
repositories.

```
./gradlew build                 # both jars and the tests
./gradlew :forge:build        # forge/build/libs/stockframe-<version>+1.20.1-forge.jar
./gradlew :fabric:build         # fabric/build/libs/stockframe-<version>+1.20.1-fabric.jar
```

## License

Code: MIT ([LICENSE](LICENSE)). Textures: All Rights Reserved ([LICENSE-ASSETS](LICENSE-ASSETS)).

Made by **KryptxPlayz**.
