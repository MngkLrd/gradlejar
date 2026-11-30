# River Weir - Forge 1.12.2

Port of River Weir 0.4.4 for Minecraft 1.12.2 Forge.

## Project scope

This module is the Forge 1.12.2 target; the companion NeoForge 1.21.1 target lives in `projects/riverweir-neoforge-1.21.1`.

## Required environment

- MCP mappings: `stable_39`
- License metadata: All Rights Reserved

- Minecraft 1.12.2
- Forge 14.23.5.2838 (build and QA baseline)
- TerraFirmaCraft 1.7.23.181 or newer 1.12.2 release
- Java 8 for building and running Minecraft 1.12.2
- Gradle 4.10.3

TFC is a hard runtime dependency. The mod will not load without it.

## Gameplay

- Place two weir posts on opposite sides of a freshwater channel.
- Select both posts with a matching net roll.
- The mod surveys the channel depth, calculates the required rolls and builds the net panels.
- Jute, bronze and iron nets have different span, depth, durability, catch interval and storage capacity.
- Nets accumulate wear and clogging. Use TFC jute net material or River Weir net twine to repair them; sneak-use an empty hand to clean them.
- Add raw fish, seeds or other accepted bait to improve catch chance.
- Open either post to inspect the catch storage and condition.

## 1.12.2 compatibility note

The 1.12.2 TFC branch does not expose the same aquatic fish entity set used by the 1.21.1 implementation. This port therefore uses a server-side passive catch cycle and inserts the TFC raw-fish item when it is available, with vanilla raw fish as a safe fallback. The structure, tier progression, maintenance, bait, storage and water restoration remain implemented.

The net mesh uses separate tier block variants because 1.12.2 block metadata cannot represent the complete modern state set. A catch marker is shown briefly on the relevant panel; the modern flowing-water visual state is not available on this loader.

## Build

Open this folder in IntelliJ IDEA with a Java 8 JDK, or run:

```bash
gradle build
```

Expected output:

`build/libs/riverweir-forge-mc1.12.2-0.4.4.jar`

## Resource textures

Texture files are stored as lossless Base64 source payloads (.png.b64) because the repository writer is text-only. The Gradle processResources task decodes them into normal PNG resources before packaging. The resulting JAR contains ordinary PNG files.
