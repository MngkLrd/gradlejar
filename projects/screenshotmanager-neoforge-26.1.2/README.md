# Screenshot Manager 0.10.0 — NeoForge 26.1.2

Client-only port of Screenshot Manager Studio 0.10.0.

- Minecraft 26.1.2
- NeoForge 26.1.2.126
- Java 25
- Gradle 9.2.1

Build: `gradle --no-daemon clean build`. Core smoke tests run through `check`.

Depth capture and entity cutout are currently unavailable on the 26.x GPU render-state pipeline. 2x capture is experimental and requires in-game verification with Iris and supported GPU limits.

This is a client candidate, not a QA-5 release. Verify editor GUI, camera, screenshot interception, GIF capture, clipboard and rendering in the target game before publication.
