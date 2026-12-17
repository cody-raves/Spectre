# Spectre Client

A Fabric client for Minecraft with a custom interface and client-side modules.

**Created by NOTDEATHLYATALL.**

## Supported versions

- Minecraft 1.21.11
- Minecraft 26.2
- Fabric Loader
- Fabric API
Please try porting the mod for your other wanted version, It took 2 Week, 25+ hours to port this mod to 1.21.11. Imagine porting to all versions and loaders💀
## Features

- Custom Spectre menu. Press **Right Shift** to open it.
- Combat, movement, render, client, misc, and visual modules.
- Windows module for the game window name and icon.
- Anticheat module with local movement and reach checks.
- HUD tools, maps, media tools, account tools, and builder tools.
- Theme, profile, hotkey, and appearance settings.

Anticheat checks are client-side heuristics. They can report false positives. They do not prove that a player is cheating.

## Install

1. Install the matching Minecraft version.
2. Install Fabric Loader and Fabric API.
3. Download the matching Spectre JAR from the repository releases.
4. Put the JAR in the instance `mods` folder.
5. Start Minecraft and press **Right Shift**.

## Build from source

Use Java 21 for the Minecraft 1.21.11 client:

```sh
JAVA_HOME=/path/to/jdk21 ./gradlew :Spectre-1.21.11:build
```

Use Java 25 for the Minecraft 26.2 client:

```sh
gradle :Spectre-26.2:build
```

The 1.21.11 JAR is created in:

```text
Spectre-1.21.11/build/libs/
```

The 26.2 JAR is created in:

```text
Spectre-26.2/build/libs/
```

## Project folders

- `Spectre-1.21.11/` — Minecraft 1.21.11 client.
- `Spectre-26.2/` — Minecraft 26.2 client.
- `docs/` — project documentation.
- `tools/` — build and documentation tools.

## Safety and privacy

Spectre does not provide cracked account support. Use official Minecraft accounts. Review the source before using the client and keep your account secure.

## License

This project is licensed under GPL-3.0-only. See [LICENSE](LICENSE).
