# WorldLogic: Fauna 0.1.1 — test candidate

Minecraft 1.21.1 NeoForge / Java 21. Requires Core 1.5.8 with `fauna_ecology` v1 rev3 and animations v1 rev0, or a later backward-compatible Core. Configure Gradle with `-PworldlogicCoreJar=/absolute/path/core.jar` or `WORLDLOGIC_CORE_JAR`. No copied Core stubs or bundled Core classes.

## Current candidate verification — 2026-11-30

- Candidate artifact: GitHub Actions run 46365040034, artifact 15351648722, named `fauna-0.1.1-NOT-RELEASE`.
- JAR: `worldlogic-fauna-neoforge-mc1.21.1-0.1.1.jar`.
- SHA-256: `ccd90a59af4fb0138f7ac606dac9724b2ab6ec3c40ee5dfa958722a377e87ac1`.
- Java 21 / Gradle 9.2.1 / NeoForge 21.1.262 / Minecraft 1.21.1.
- Build and contract tests passed: eye texture validation; geometry contract for 17 species and 3,141 poses; 67 routine clips, 570 tracks and 119,838 motion samples; species contracts.
- Dedicated-server QA reached level 4 with Core 1.5.8. All 17 species registered and summoned; Core profiles and lifecycle adapters passed.
- This is an installable test candidate, not a release. The Build Hub profile remains draft. Formal Art Review Lock and real client rendering/motion QA are still pending.

## Current content and ownership

Seventeen terrestrial species have individual models, original textures, spawn eggs, habitat tags/modifiers and provisional loot. Core owns pregnancy, sex, age, social rank, needs, fear, memory, parent following, hunting decisions and populations. Fauna supplies species models, attributes, native spawn data, melee and lower-priority direct-injury/fire panic. Sex is synchronized from Core; deer males have antlers while females and juveniles do not. Core owns routine playback, timing, priority, blending and network synchronization; Fauna maps Core behavior snapshots to 67 species-specific routines and 12 accepted-hit clips. No duplicate persistent sex, fatigue, fear or behavior simulation.

Native spawn uses approved per-species habitat sets, including matching vanilla and WorldLogic biomes; vanilla animal spawns are not globally suppressed. Bears and lynx spawn individually, with reproduction capped at three. Bear fish hunting remains deferred pending Aqua coordination. Authentic wildebeest and African wild dog sound sources are documented, but recordings are not bundled yet; current sound fallbacks are provisional.

Operator fixture `/worldlogic_fauna qa integration` checks profile registration, behavior registration, sex presentation, same-type child handling, juvenile/old/adult scale and attributes, and unloaded habitat/population semantics. It does not certify births, real herd movement, hunting, natural spawning or graphical rendering.

---

## Historical development notes## Eight-species content expansion
Moose, European bison, African wild dog add three original articulated models and textures, spawn eggs, biome modifier tags, provisional loot and native melee follow-through clips. The wild dog is the first addon pack-hunter, cap four, prey rabbit/sheep/chicken. Core controls actual hunting and interactions. Moose has male-only adult antlers. Existing five registry IDs unchanged. All new tuning provisional; server/client build and Art Review Lock remain unverified.

## Eleven-species content expansion
Reindeer, saiga and snow leopard add three original articulated models and textures, spawn eggs, biome modifier tags, provisional loot and snow leopard accepted-hit clip. Adult reindeer both sexes have antlers (seasonal shedding not implemented); saiga horns male-only. Snow leopard prey includes rabbit, sheep, goat, chicken and red deer. Core controls hunting, reproduction and populations. Existing eleven-species content uses Map.ofEntries instead of Map.of's ten-entry limit. Formal build, gameplay and graphical QA pending. Core population recovery and passive ground forage rely on grass; tundra non-grass forage and recovery require Core coordination.

## Seventeen-species content expansion
Badger, wolverine, musk ox, lemming, blue wildebeest and spotted hyena: six original articulated models and textures, spawn eggs, biome tags/modifiers, provisional vanilla sounds and loot. Five additional melee follow-through clips. New food links: wolverine and lynx to lemming; hyena and wild dog to wildebeest. Hyena pack maximum five. Adult musk ox and wildebeest both sexes have horns; hidden on juvenile presentation. Native Core behavior only. Burrowing, scavenging and tundra-specific forage/recovery not implemented. Current candidate build and server QA pass; client rendering and Art Review Lock remain pending.


## Species-specific routine animation iteration
All 17 species have 67 original idle/rest/eligible forage/guard/rival loops plus 12 accepted-hit clips. Fauna maps Core-owned behavior snapshots to these species clips using Core 1.5.8 animation API v1 rev0; Core owns playback, timing, priority, blending and network synchronization. Recumbent rest uses an articulated root, four legs and four shins, with per-rig ground offsets calibrated against baked cuboids. This does not add a separate sleep mechanic or change hitboxes. NeoForge build, contract tests and dedicated-server QA now pass; client visual QA and Art Review Lock remain pending. This branch is a test candidate, not a release.


## Recumbent rest iteration
17 standing REST loops replaced by individual lying poses with four articulated legs, full-model support, head/tail tuning and breathing. Published Core 1.5.8 animation API v1 rev0 is required. Fauna maps Core behavior snapshots to registered clips; Core remains the only playback/blending/sync engine. The clip enters over 16 ticks, holds through the loop and blends up when Core's actual REST mode ends; urgent motion/injury cancels REST without holding AI. Eyes and hitboxes unchanged. Geometry contracts and NeoForge compilation pass; real client visual QA remains pending.


### Core compatibility
Build against the existing Core 1.5.8 API: fauna ecology v1 rev3 and animations v1 rev0. Species routine choice is a thin mapping from Core's behavior snapshot; all animation playback, timing, transitions and synchronization remain Core-owned. No changes to Core are part of this addon.
