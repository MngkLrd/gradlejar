# Fresh Start 0.1.2

A small New Year-themed progression mod for Minecraft 1.21.1 NeoForge.

## Creative inventory

The mod has its own creative tab. It appears before Spawn Eggs and contains:

- Resolution Journal
- Star of Hope

The tab is named **Fresh Start** in English and **Новогоднее** in Russian. Its icon is the Star of Hope.

## How it works

Craft a Resolution Journal with a book, paper and gold nuggets. Use it to receive one personal resolution. Use it again to check progress; sneak-use it to abandon the current resolution.

Choose from four goals:

- Explorer: visit 5 different biomes.
- Miner: mine 24 ore blocks.
- Builder: place 64 blocks.
- Guardian: defeat 15 hostile mobs.

Complete a goal to receive a Star of Hope. Use the star for Luck I (60 seconds) and Absorption I (20 seconds). The star is consumed on use.

Progress belongs to the player, survives death, and is tracked server-side. The explorer goal counts unique biome IDs, so revisiting the same biome does not add progress. Ore recognition uses vanilla block tags, and hostile kills use the vanilla Enemy interface so modded hostile mobs can count too.

## Commands

- /freshstart status — show the active resolution.
- /freshstart selftest all — operator-only server regression test, including the creative-tab registration and item list.

## Compatibility

- Minecraft 1.21.1
- NeoForge 21.1.x (CI-tested on 21.1.262)
- Java 21
- No external runtime dependencies

Install on the server and every client. In singleplayer, install it in the local mods folder.

## Build

Run gradle build. The JAR is written to build/libs/freshstart-neoforge-mc1.21.1-0.1.2.jar.
