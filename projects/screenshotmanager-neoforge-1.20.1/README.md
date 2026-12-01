# Screenshot Manager 0.10.0 — neoforge 1.20.1

Client-only neoforge port of Screenshot Manager Studio 0.10.0.

- Minecraft 1.20.1
- neoforge 47.1.106
- Java 17
- Gradle 9.2.1

The 1.20.1 adapter uses legacy Forge render/client tick phases while retaining the editor, photo tools, image pipeline, film looks, thumbnail studio, library, panorama and capture logic.

Build: `gradle --no-daemon clean build`. The core smoke suite is part of `check`.

This is a client-only project. A successful build is not visual approval; full GUI, camera, screenshot and render-target behaviour still need in-game validation before QA-5 publication.
