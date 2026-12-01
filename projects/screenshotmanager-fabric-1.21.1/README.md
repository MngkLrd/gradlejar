# Screenshot Manager 0.10.0 — Fabric 1.21.1

Client-only Fabric port of Screenshot Manager Studio 0.10.0.

- Minecraft 1.21.1
- Fabric Loader 0.17.3 / Fabric API 0.116.7
- Java 21
- Gradle 8.14.3

The port retains the 0.10.0 editor, image processing, layers, media library, thumbnail studio, film looks, photo presets, depth capture, panorama and flyby tools. Fabric lifecycle/render hooks replace NeoForge events; screenshot discovery is attached to the vanilla screenshot call.

Build with `gradle --no-daemon clean build`. The core smoke suite runs as part of `check`.

The automated client workflow is a development smoke test, not final visual approval. Camera/render behaviour and the complete GUI still require in-game validation before QA-5 publication.
