# Fauna species content API v1 revision 7
FaunaContent.KEY exposes immutable species, ecology and behavior declarations through typed Core discovery. `FaunaSpecies.all()/find(id)`, `FaunaEcologyPresets.all()/find(id)`, `FaunaBehaviorPresets.all()/find(id)` are the same authoritative addon configuration. Width/height are blocks, health/attack Minecraft points, speed vanilla movement attribute, follow range/territory/perception blocks, thermal [-1,1], moisture [0,1], lifecycle game days. Core groupLimit is local reproduction capacity, not literal group size.
Requires `worldlogic:fauna_ecology` v1 rev3 and `worldlogic:animations` v1 rev0. CoreFaunaBridge registers species, lifecycle and behavior in common setup. Core is authoritative for age, sex, needs, trust, fatigue, pregnancy, parent identity, population and behavior. Fauna uses derived synchronized sex (no persistence of this flag) and existing stage presentation cache. Clients do not query or simulate Core. Core snapshot/individual/behavior/habitat/population are authoritative.
Development only. Operator integration fixture exists, not executed. No runtime linkage verified.

`FaunaInteractionPresets` is exposed through FaunaContent and registered in Core `registerInteractions`. No duplicate social state. Runtime fixture checks actual `interactions` profile.

`FaunaMotionClips.attacks()/attack(species)` expose immutable original accepted-hit clips. `FaunaAnimationBridge` registers them on both sides; playback starts only after successful native melee, never on a rejected or juvenile hit. `FaunaClient` registers all 17 Fauna model rigs; Core LivingAnimationMixin applies and restores layers. Fauna maps Core forage/rest/rival/guard behavior snapshots to registered clips; Core controls playback, timing, blending and sync. No local playback state or extra damage. Fauna maps Core-owned behavior snapshots to per-species clips using the existing rev0 API; no Core extension is required.

Catalog now includes moose, European bison and African wild dog. Pack hunting is declared only for the wild dog, with a four-member cap. All new entries are registered via existing Core contracts.

Catalog now includes reindeer, saiga and snow leopard, totaling eleven species. Public contract shape unchanged. All new entries use Core ecology and animation.

Catalog now includes six new species, totaling seventeen. Public method signatures unchanged; two pack hunters and new prey links use existing Core profiles.


### Species routine clips (published Core animation capability v1 rev0)
FaunaRoutineClips exposes immutable original per-species routine definitions: idle and rest for all 17, forage only for ground-foraging profiles, guard only for parental defense/escort profiles, rivalry only for opted-in species. Core owns clip playback, priority, token, blending and synchronization via registerClip/play/stop/playback. Fauna only maps Core-owned behavior snapshots to species clips; no duplicated ecology or AI. The rig verifies actual bone availability at construction. The existing published Core 1.5.8 API v1 rev0 is sufficient; no Core extension is required. Existing melee clips remain priority 60. Native gait remains a baseline; these are additive routine poses, not new sleep, burrow or feeding mechanics. Visual QA pending.


### Recumbent rest (requires Core animations v1 rev0)
All 17 REST clips lower the whole rig, fold four legs and four shins, pose the head and tail, and hold a recumbent posture with restrained breathing. Static per-species root offsets are calibrated against baked cuboids; Core owns playback, blending, priority and sync. No second sleep clock, collision change or gameplay sleep mechanic. The client attenuates ordinary look/gait from Core playback. A dedicated transparent eye pass places eyes forward on Fauna-authored species up to 2.2 blocks high and 2.0 blocks wide; larger Fauna species use lateral eyes. Vanilla models retain their existing eye textures, avoiding duplicate eyes. Static geometry is not in-game visual certification.


### Compatibility with published Core 1.5.8
Fauna requires `worldlogic:fauna_ecology` v1 rev3 and `worldlogic:animations` v1 rev0. It registers all original attack and species-routine clips with Core's existing `registerClip` contract. The addon reads Core's authoritative `BehaviorSnapshot.mode()` and maps it to the appropriate species clip; Core alone owns clip playback, time, priority, blending and synchronization through `play`, `stop` and `playback`. No Core API extension, source modification or replacement Core JAR is required.


## Habitat and eye placement
Fauna spawn profiles and biome tags include vanilla Minecraft habitat biomes alongside WorldLogic biomes. The entity placement predicate checks the declared species habitat set directly and does not require the biome namespace to be worldlogic. Eye placement is front-facing by default; lateral eyes are reserved for species exceeding 2.2 blocks in height or 2.0 blocks in width. These are model presentation rules, not Core ecology changes.


Current follow-ups: vanilla fauna interaction coverage is tracked in Core issue #268; Fauna does not duplicate Core AI. Sheep breed targets are documented in SHEEP-BREEDS.md but not yet rendered. Species-specific audio candidates and licenses are documented in SOUND-SOURCES.md; the audio files are not yet bundled.
