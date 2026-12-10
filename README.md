# ShadowMantle

Client-side Fabric QoL mod for Minecraft 1.21.10, focused on Hypixel-style SkyBlock servers.

## Features

- Bazaar scanner, price tracking and tooltips
- Dungeon chest calculator
- Dungeon mob and ally highlighting
- Dungeon navigation, door guidance and score tracking
- Hypixel dungeon minimap with calibrated room layout, live local-player position and teammate markers
- Three Weirdos solver and reward-chest highlighting
- Chocolate Factory rabbit optimizer, upgrade highlighting and optional auto-upgrade
- Chronomatron, Ultrasequencer and Superpairs helpers
- Configurable HUD overlays, settings GUI, nickname tools and configuration sharing

All supported features are included in the standard mod JAR. Runtime settings control feature behavior; the build does not remove source files or generate reduced variants.

## Requirements

- Minecraft 1.21.10
- Fabric Loader 0.17.2
- Fabric API 0.138.4+1.21.10
- Java 21

## Build

Linux/macOS:

```bash
./gradlew clean build
```

Windows:

```bat
gradlew.bat clean build
```

The full mod JAR is written to `build/libs/`. Gradle's `build` lifecycle also runs the unit tests.

## Development

Run the Fabric development client with `./gradlew runClient` (Windows: `gradlew.bat runClient`).

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for package responsibilities, lifecycle boundaries and subsystem notes.

## Configuration and local data

Settings are stored in `.minecraft/config/shadowmantle.properties`. Nickname data, Bazaar prices and preserved database backups are stored under `.minecraft/config/shadowmantle/`.

Gradle dependency checksums are maintained in `gradle/verification-metadata.xml`. Review checksum changes when dependencies are updated.

The optional nickname feature changes the client-side Minecraft session identity to an offline nickname. It does not provide a new authenticated account or access token; some online servers may reject that session.

## License

MIT. See [LICENSE](LICENSE).
