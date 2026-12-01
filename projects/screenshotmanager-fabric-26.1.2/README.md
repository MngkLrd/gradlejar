# Screenshot Manager 0.10.0 — Fabric 26.1.2

Client-only port of Screenshot Manager Studio 0.10.0.

- Minecraft 26.1.2
- Fabric Loader 0.19.5
- Fabric API 0.155.3+26.1.2
- Java 25

The editor, film looks, color grading, photo presets, project storage, thumbnail studio and library are shared with the NeoForge port. The client adapter uses Fabric key, tick, HUD and render hooks.

Depth capture and entity cutout are currently unavailable on the 26.x GPU render-state pipeline. 2x capture remains experimental and requires an in-game check, especially with Iris.

Build: `gradle --no-daemon clean build`. Core smoke tests run through `check`.

This is a client candidate, not a QA-5 release. Verify GUI, camera, screenshot interception, GIF capture, clipboard and rendering in the target game before publication.
