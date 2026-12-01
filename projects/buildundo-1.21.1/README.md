# Build Undo 0.1.0

A lightweight, vanilla-style undo/redo for ordinary player block placements on Minecraft 1.21.1 NeoForge.

## Controls

- **Ctrl+Z**: undo the most recent tracked block placement
- **Ctrl+Y**: redo the most recently undone placement
- **/buildundo undo**
- **/buildundo redo**
- **/buildundo status**

Keys can be rebound in Controls. The commands work without using the keybinds.

## Behaviour

- Tracks up to 50 recent placements per player.
- Works in Survival and Creative.
- Survival undo returns the consumed block item; redo consumes that same item again.
- Creative placements do not create or consume items during undo/redo.
- Multi-block placements, block-entity blocks (chests, furnaces, signs, etc.) and placements not made by a normal BlockItem are deliberately excluded.
- Undo/redo is refused if the target block has changed, its chunk is unloaded, the player changed dimension, or the position is more than 64 blocks away.
- History is session-only and clears when the player disconnects or the server stops.
- Only block placements are tracked in this MVP. Block breaking is not recorded.

For multiplayer, install the mod on the server and on clients that want the keybinds. The server owns the history and validates every undo/redo operation.

Operators can run **/buildundo selftest** to execute the server-side placement/undo/redo regression check used by CI.

## Build

- Minecraft 1.21.1
- NeoForge 21.1.x (CI runtime: 21.1.262)
- Java 21
- Gradle 9.2.1

Run **gradle build**. The JAR is written to **build/libs/**.
