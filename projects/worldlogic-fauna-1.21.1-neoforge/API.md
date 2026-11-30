# Fauna species content API v1 revision 7
FaunaContent.KEY exposes immutable species, ecology and behavior declarations through typed Core discovery. `FaunaSpecies.all()/find(id)`, `FaunaEcologyPresets.all()/find(id)`, `FaunaBehaviorPresets.all()/find(id)` are the same authoritative addon configuration. Width/height are blocks, health/attack Minecraft points, speed vanilla movement attribute, follow range/territory/perception blocks, thermal [-1,1], moisture [0,1], lifecycle game days. Core groupLimit is local reproduction capacity, not literal group size.
Requires `worldlogic:fauna_ecology` v1 rev3 and `worldlogic:animations` v1 rev0. CoreFaunaBridge registers species, lifecycle and behavior in common setup. Core is authoritative for age, sex, needs, trust, fatigue, pregnancy, parent identity, population and behavior. Fauna uses derived synchronized sex (no persistence of this flag) and existing stage presentation cache. Clients do not query or simulate Core. Core snapshot/individual/behavior/habitat/population are authoritative.
Development candidate. Fauna 0.1.2 compiled against the verified Core 1.5.8 artifact and passed dedicated-server QA-4 in workflow run 46376229228. Vanilla habitat/tag parity, eye texture, baked geometry and motion contracts passed. Real client rendering remains pending.

`FaunaInteractionPresets` is exposed through FaunaContent and registered in Core `registerInteractions`. No duplicate social state. Runtime fixture checks actual `interactions` profile.

`FaunaMotionClips.attacks()/attack(species)` expose immutable original accepted-hit clips. `FaunaAnimationBridge` registers them on both sides; playback starts only after successful native melee, never on a rejected or juvenile hit. `FaunaClient` registers five actual model rigs; Core LivingAnimationMixin applies and restores layers. Core routine clips control forage/rest/rival/guard directly. No local playback state or extra damage. Fauna maps Core-owned behavior snapshots to the correct species clip; Core remains the only playback engine.

Catalog now includes moose, European bison and African wild dog. Pack hunting is declared only for the wild dog, with a four-member cap. All new entries are registered via existing Core contracts.

Catalog now includes reindeer, saiga and snow leopard, totaling eleven species. Public contract shape unchanged. All new entries use Core ecology and animation.

Catalog now includes six new species, totaling seventeen. Public method signatures unchanged; two pack hunters and new prey links use existing Core profiles.


### Species routine clips (Core animation capability v1 rev0)
FaunaRoutineClips exposes immutable original per-species routine definitions: idle and rest for all 17, forage only for ground-foraging profiles, guard only for parental defense/escort profiles, rivalry only for opted-in species. Core owns clip playback, priority, token, blending and synchronization via registerClip/play/stop/playback. Fauna only maps Core-owned behavior snapshots to species clips; no duplicated ecology or AI. The rig verifies actual bone availability at construction. The existing published Core 1.5.8 API v1 rev0 is sufficient; no Core extension is required. Existing melee clips remain priority 60. Native gait remains a baseline; these are additive standing-rest/alert/forage poses, not new sleep, burrow or feeding mechanics. Visual QA pending.


### Recumbent rest (requires Core animations v1 rev0)
All 17 REST clips now lower the whole rig, fold four legs and four shins, pose the head and tail, and hold the recumbent posture with restrained breathing. Core applies `ground_root` support correction to the baked hierarchy and owns entry/exit, cancellation, priority and sync. No second sleep clock, collision change or gameplay sleep mechanic. The client attenuates ordinary look/gait from Core playback. Eyes retain existing textures. Static geometry is not in-game visual certification.


### Compatibility with published Core 1.5.8
Fauna requires `worldlogic:fauna_ecology` v1 rev3 and `worldlogic:animations` v1 rev0. It registers all original attack and species-routine clips with Core's existing `registerClip` contract. The addon reads Core's authoritative `BehaviorSnapshot.mode()` and maps it to the appropriate species clip; Core alone owns clip playback, time, priority, blending and synchronization through `play`, `stop` and `playback`. No Core API extension, source modification or replacement Core JAR is required.


### Natural spawn and vanilla biome coverage
Each species' immutable ecology preset is the authoritative exact biome allow-list. The matching biome tags under data/worldlogic_fauna/tags/worldgen/biome/*_habitat.json contain the same IDs. Both declared minecraft: and worldlogic: biomes are valid; no namespace-only gate is used. Species are registered as CREATURE spawns and share the vanilla creature population cap. Per-species weights favor addon wildlife without removing vanilla spawn entries or blocking explicit spawn eggs, breeding, spawners or commands. A separate configurable Core-owned vanilla wildlife density policy is tracked in repository issue #268.
