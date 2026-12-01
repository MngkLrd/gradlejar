# Screenshot Manager 0.10.0 porting matrix

## Full Studio edition
- Minecraft 1.18.2: Forge, Fabric
- Minecraft 1.19.2: Forge, Fabric
- Minecraft 1.20.1: Forge, NeoForge, Fabric
- Minecraft 1.21.1: NeoForge, Fabric
- Minecraft 1.21.4: Fabric (extended compatibility target)
- Minecraft 26.1.2: NeoForge, Fabric
- Minecraft 26.2: NeoForge, Fabric
- Minecraft 26.3: NeoForge, Fabric

The 1.18.2 and 1.19.2 Fabric adapters use the GUI and camera APIs shipped by those game versions. Camera roll uses the Mojang Quaternion implementation on these versions; newer targets use the newer camera math API. The 1.18.2 FOV setting is exposed as a direct Options field and is adapted separately.

## Classic Edition
- Minecraft 1.12.2: Forge
- Minecraft 1.16.5: Forge, Fabric

The Classic Edition is intentionally limited to the stable legacy workflow: F2 screenshot preview, O to open the latest screenshot, copy to system clipboard, and open the screenshots folder. It does not claim parity with the modern Studio editor. Java 8 and the legacy client UI/rendering APIs make a direct source-level port of the modern editor inappropriate.

## Verification
Every target is built by the repository Build Hub from its own isolated project directory and profile. A successful Gradle build produces a QA candidate. Client GUI, capture timing, clipboard behavior, shader compatibility, and render-path behavior still require the client-side QA-5 validation before a production release is authorized.
