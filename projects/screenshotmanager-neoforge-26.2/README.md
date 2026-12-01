# Screenshot Manager 0.10.0 — NeoForge 26.2

Client-only port of Screenshot Manager Studio 0.10.0.

- Minecraft 26.2
- NeoForge 26.2.0.90
- Java 25
- Gradle 9.2.1

The port adapts the studio screens to the 26.x render-state extraction API and updates key mapping, texture and client lifecycle integration. All source features remain in the project; the actual camera/render compatibility is subject to the target build and in-game validation.

Build: `gradle --no-daemon clean build`. The core smoke suite runs through `check`.

This is a client candidate, not a QA-5 release. GUI, camera, depth and high-resolution capture require a real game-client pass before publication.
