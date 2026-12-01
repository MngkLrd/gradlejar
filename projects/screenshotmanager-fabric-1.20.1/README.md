# Screenshot Manager 0.10.0 — Fabric 1.20.1

Client-only Fabric port of Screenshot Manager Studio 0.10.0.

- Minecraft 1.20.1
- Fabric Loader 0.17.3 / Fabric API 0.92.6
- Runtime Java 17; build JDK 21
- Gradle 8.14.3

The port retains the editor, photo tools, image pipeline, film looks, thumbnail studio, library, panorama and capture logic. Fabric lifecycle/render hooks replace NeoForge events; Java 21 collection helpers are replaced for Java 17 runtime compatibility.

Build with `gradle --no-daemon clean build`. The core smoke suite runs through `check`.

The automated client workflow is not final visual approval. Full GUI, camera, screenshot and render-target behaviour still require in-game validation before QA-5 publication.
