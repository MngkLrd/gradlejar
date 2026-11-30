# WorldLogic: Fauna 0.1.2 — test candidate

Minecraft 1.21.1 NeoForge / Java 21. Requires Core 1.5.8 with fauna_ecology v1 rev3 and animations v1 rev0, or a later backward-compatible Core. Configure Gradle with -PworldlogicCoreJar=/absolute/path/core.jar or WORLDLOGIC_CORE_JAR. No copied Core stubs or bundled Core classes.

## 0.1.2 changes

- All 17 species now declare suitable vanilla 1.21.1 biome habitats as well as WorldLogic biomes. The previous namespace-only spawn gate is removed; biome modifier tags and Core habitat presets use the same biome set.
- Fauna spawn weights are raised and balanced by species so custom wildlife can use the shared CREATURE population budget rather than appearing only as rare additions.
- Saiga muzzle geometry is lowered and reshaped so the front eye pixels are not hidden by the snout. The geometry contract now traces each actual eye-texture pixel through the baked model and rejects cuboid occlusion.
- Explicit vanilla spawn reasons remain untouched. Vanilla livestock are not removed. A separate Core-owned, configurable natural vanilla wildlife density policy is requested in issue #268; this addon does not install a competing global spawn veto.

## Verification — 2026-11-30

- Candidate workflow: run 46376229228; artifact 15356363197 (fauna-0.1.2-NOT-RELEASE).
- JAR: worldlogic-fauna-neoforge-mc1.21.1-0.1.2.jar.
- SHA-256: 909ca68adbeb9368f56d36374b68138ac2f96fa80ba2be10615110455ba01232.
- Verified Core 1.5.8 dependency SHA-256: 4544e1647caa3548c2fbe5c96ec632421d8084062c5395b260b838f069638f2b.
- Java 21 / Gradle 9.2.1 / NeoForge 21.1.262 / Minecraft 1.21.1.
- Compile and contracts passed: eye texture (saiga pixels 89,7 and 90,7); baked geometry (17 species, 3,141 poses, including saiga eye-ray occlusion); motion (67 routines, 570 tracks, 119,838 samples); species and habitat-tag parity.
- Dedicated-server Core 1.5.8 integration passed QA-4. All 17 species registered and summoned; Core lifecycle adapters passed.

Real client rendering/motion review and formal Art Review Lock are still required; no graphical PASS is claimed. This is an installable test candidate, not a release. The Build Hub profile remains draft.

## Current content and ownership

Seventeen terrestrial species have individual models, original textures, spawn eggs, habitat tags/modifiers and provisional loot. Core owns pregnancy, sex, age, social rank, needs, fear, memory, parent following, hunting decisions and populations. Fauna supplies species models, attributes, native spawn data, melee and lower-priority direct-injury/fire panic. Sex is synchronized from Core; deer males have antlers while females and juveniles do not. Core owns routine playback, timing, priority, blending and network synchronization; Fauna maps Core behavior snapshots to 67 species-specific routines and 12 accepted-hit clips. No duplicate persistent sex, fatigue, fear or behavior simulation.

Bears and lynx spawn individually, with reproduction capped at three. Bear fish hunting remains deferred pending Aqua coordination. Authentic wildebeest and African wild dog sound sources are documented, but recordings are not bundled yet; current sound fallbacks are provisional.

Operator fixture /worldlogic_fauna qa integration checks profile registration, behavior registration, sex presentation, same-type child handling, juvenile/old/adult scale and attributes, and unloaded habitat/population semantics. It does not certify births, real herd movement, hunting, natural spawning or graphical rendering.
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
