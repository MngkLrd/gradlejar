# WorldLogic Excavation 0.7.0
Development candidate for Minecraft 1.21.1 NeoForge; see API.md. Core 1.5.8 (animation API v1 rev0) is a required build/runtime dependency. Separate press per strike; no held mining. Source includes vanilla raw rock and ore families plus the five Core rocks and ten Core ore families. Do not publish or merge as production until Core's exact artifact, combined runtime, and visual QA pass.

Reference: TreeChopper 0.9.1 branch worldlogic-treechopper-0.5.0 @ 3249de4 (TreeChopperApi, ChopNetwork, CutProgress, CutGeometry, CutWoodModel). ADAPT discrete authenticated strike, persistent damage and chunk-baked geometry; independent 3D rock voxel carving on six faces and conserved fractional ore. INTEGRATE Core #262 actual typed excavation and material contracts. REJECT pebble integration for stone after owner's revision; TreeChopper's rockForSurface and looseFind are read-only and no longer needed. No upstream copied art; source texture references only. The project is isolated from other modules and doesn't mutate Core or TreeChopper.

0.2.1: vanilla-effective mining-time correlation (1.5× soil/rock, 2× ore), feasible separate-click count and distributed tick cadence; 16 compact soil variants with native final loot; bare hands soil allowed. Single-strike exception for near-instant vanilla blocks. Sand/gravel and farmland remain vanilla until their special lifecycle can be preserved. Gradle verification source set fixes previous test-discovery error.

0.2.1 consumes Core rev21 protection-only check and original state, charges successful intermediate hits exactly once, delegates final mining to Core, verifies Core mineral product destinations. 1.5.3 exact binary joint server diagnostic.

0.3.0: irregular position-dependent chips on all six faces, old saves migrated, hold attack or click, two torches from small coal fragment and stick. Exact Core 1.5.3 retained.

0.4.0: Core-derived contact-angle/hardness/fatigue chip shapes, short one-handed mining pose in first/third person, bilingual Patchouli entries and native chapter, generated geometry preview, live timing command. No client screenshot or graphical QA claim.

0.5.0: differentiated material chip shapes, shovel-only soil layers, host dust and source chips, native impact/crack audio, revealed mineral clusters, two-handed pose (empty offhand). #279 pending directional fabric contract. No time multiplier change.

0.6.0: work-correlated voxel removal, independently encoded shoulder, float timing boundary correction, retained target, two-tick validated impact windup, position-seeded inclusions, updated guide and approximate shared grip. Graphical and actual network held-input evidence remain required.

0.6.1: reuse immutable cached voxel prefixes without altering persisted shapes; reuse the face mask, bound incoming requests to one per player tick, clear retained aim/cadence and pending work on disconnect/dimension transition, and revalidate the queued target at impact. Cold/warm geometry parity and session gate regression added. Core 1.5.3 exact diagnostic retained; no new API or save schema.

0.7.0: Core 1.5.8 animation API v1 rev0 now owns mining action playback, interpolation, lifetime and tracking-client synchronization. Excavation registers separate pickaxe/shovel clips for both dominant hands; Core drives third-person PlayerModel, while Core also applies main_hand/off_hand transforms to first-person held items. Excavation adds only a narrow support-arm renderer for the otherwise hidden empty offhand, sampling Core's off_hand track without applying the held-item transform twice. The old local pose clock and mining-pose packet are removed. Progressive voxel removal now uses exact histogram selection instead of sorting up to 4096 ranks; geometry and model caches synchronize only lookup/insertion, with immutable mesh generation outside cache locks. Iron fragments now have distinct 16x16 small/medium/large sprites. No change to hit count, work target, removed voxel volume or mineral reserve.

Visual QA criteria for geometry, silhouette and pixel-art review: [Structure QA](../../docs/art/STRUCTURE-QA.md).

Core-owned textures referenced through the shared `worldlogic` namespace are supplied by the required Core dependency and are not copied into this addon. Local asset QA reads required mod dependencies from `META-INF/neoforge.mods.toml` and reports those references as external rather than treating a partial shared namespace as a missing local texture.
