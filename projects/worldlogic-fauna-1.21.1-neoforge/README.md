# WorldLogic: Fauna 0.1.0 — Core 1.5.8 animation integration draft
Minecraft 1.21.1 NeoForge / Java 21. Requires Core 1.5.8 with fauna_ecology v1 rev3 and animations v1 rev0 (inspected source cd6434adcb7fa37e5ad6127cdaec9fbede897838 or compatible later). Configure Gradle with -PworldlogicCoreJar=/absolute/path/core.jar or WORLDLOGIC_CORE_JAR. No copied Core stubs or bundled Core classes. Older Core 1.5.5 not sufficient for this branch.
Five terrestrial species, individual models, original textures, temporary vanilla sound fallbacks and loot. Verified free recordings for wildebeest and African wild dog are documented in SOUND-SOURCES.md; audio files are not bundled yet. Registers species, lifecycle adapters and behavior profiles through typed Core discovery. Core exclusively owns pregnancy, sex, age, social rank, needs, fear, memory, parent following, hunting decisions and populations. Fauna retains melee and lower-priority direct-injury/fire panic, models, attributes, and native spawn data. Deer males have antlers; females and juveniles do not. Sex is synchronized from Core; Core now directly supplies routine playback. No additional persistent sex, fatigue, fear or behavior simulation. Honey bottle removed from bear food until Core consumption handles container remainder; terrestrial rabbit remains valid food and prey.
Native spawn uses approved per-species habitat biome sets. The 17 species now include matching vanilla Minecraft biomes as well as WorldLogic biomes; vanilla animal spawns are not globally suppressed. Solitary bear and lynx spawn individually but reproduction cap is three. Bear fish hunting intentionally deferred pending Aqua coordination.
**Development draft:** NeoForge compile, production server/client rendering, Art Review Lock and joint QA NOT_RUN. Core 1.5.7 candidate artifact from run 46256533977, artifact 15308545938, was retrieved and SHA-256 verified (da5c4cedef4cff04be4d49abfd781d7ac0dfd9c1ba0ab903303d33325f6c98bc); javap confirms revision 3 and both interaction methods. Fauna joint compilation/runtime still not executed. Build Hub profile remains draft; no release.
Operator fixture: /worldlogic_fauna qa integration checks profiles, behavior registration, sex presentation, unadded same-type child, juvenile/old/adult scale and attributes, and unloaded habitat/population semantics. It does not certify births, real herd movement, hunting, natural spawning or graphical rendering.

Core interaction profiles: deer and boar opt into ritual rivalry; deer/squirrel escort young; bear/boar/lynx defend young via existing melee; African wild dog and spotted hyena use Core pack-hunting profiles. Core owns all outcomes. Core 1.5.8 shared playback adopted. All 17 client rigs and species-specific melee follow-through clips are addon-authored. Fauna maps Core BehaviorSnapshot modes to registered species clips and calls the existing Core play/stop/playback API; Core owns playback, time, priority, blending and network sync. No local animation clock or duplicate ecology. See REFERENCE-ALEX-MOBS.md for model/texture reference review and limitations.

Static model hierarchy and UV allocation verified for all five revised species (122 cuboids). Standalone Java 21 compilation of exact FaunaSpecies and FaunaInteractionPresets Git blobs passed; 48 valid and 96 invalid interaction configurations and five species invariants checked. This is not a full NeoForge build or graphical test.

Build candidate Core 1.5.8 artifact available from Build Hub 46257772120, artifact 15309500309. Full Fauna NeoForge compilation and client QA still pending; local environment has no Gradle/dependency network. No finished Fauna JAR.

## Eight-species content expansion
Moose, European bison, African wild dog add three original articulated models and textures, spawn eggs, biome modifier tags, provisional loot and native melee follow-through clips. The wild dog is the first addon pack-hunter, cap four, prey rabbit/sheep/chicken. Core controls actual hunting and interactions. Moose has male-only adult antlers. Existing five registry IDs unchanged. All new tuning provisional; server/client build and Art Review Lock remain unverified.

## Eleven-species content expansion
Reindeer, saiga and snow leopard add three original articulated models and textures, spawn eggs, biome modifier tags, provisional loot and snow leopard accepted-hit clip. Adult reindeer both sexes have antlers (seasonal shedding not implemented); saiga horns male-only. Snow leopard prey includes rabbit, sheep, goat, chicken and red deer. Core controls hunting, reproduction and populations. Existing eleven-species content uses Map.ofEntries instead of Map.of's ten-entry limit. Formal build, gameplay and graphical QA pending. Core population recovery and passive ground forage rely on grass; tundra non-grass forage and recovery require Core coordination.

## Seventeen-species content expansion
Badger, wolverine, musk ox, lemming, blue wildebeest and spotted hyena: six original articulated models and textures, spawn eggs, biome tags/modifiers, provisional vanilla sounds and loot. Five additional melee follow-through clips. New food links: wolverine and lynx to lemming; hyena and wild dog to wildebeest. Hyena pack maximum five. Adult musk ox and wildebeest both sexes have horns; hidden on juvenile presentation. Native Core behavior only. Burrowing, scavenging and tundra-specific forage/recovery not implemented. Full NeoForge compile, server, client, Art Review Lock remain NOT_RUN; draft Build Hub profile unchanged.


## Species-specific routine animation iteration
All 17 species have 67 original idle/rest/eligible forage/guard/rival loops plus 12 accepted-hit clips. Fauna maps Core-owned behavior snapshots to these species clips using the existing Core 1.5.8 animation API v1 rev0; Core owns playback, timing, priority, blending and network synchronization. Recumbent rest uses an articulated root, four legs and four shins, with per-rig ground offsets calibrated against baked cuboids. This does not add a separate sleep mechanic or change hitboxes. NeoForge build and client visual QA remain pending; this branch is a test candidate, not a release.


## Recumbent rest iteration
17 standing REST loops replaced by individual lying poses with four articulated legs, full-model support, head/tail tuning and breathing. Published Core 1.5.8 animation API v1 rev0 is required. Fauna maps Core behavior snapshots to registered clips; Core remains the only playback/blending/sync engine. The clip enters over 16 ticks, holds through the loop and blends up when Core's actual REST mode ends; urgent motion/injury cancels REST without holding AI. Eyes and hitboxes unchanged. Source geometry review is separate from pending NeoForge compilation and real client QA.


### Core compatibility
Build against the existing Core 1.5.8 API: fauna ecology v1 rev3 and animations v1 rev0. Species routine choice is a thin mapping from Core's behavior snapshot; all animation playback, timing, transitions and synchronization remain Core-owned. No changes to Core are part of this addon.


## Visual and habitat correction pass
The current source branch adds a dedicated eye render pass and applies the size-based front/side eye rule across all 17 rigs. It removes fully hidden duplicate rump cuboids and insets the overlapping chest, head, tail and leg joints called out on blue wildebeest and African wild dog. Species habitat presets and biome tags now include vanilla equivalents; the previous worldlogic-only spawn guard is removed. No JAR build or in-game visual certification has been run for this pass.


Current follow-ups: vanilla fauna interaction coverage is tracked in Core issue #268; Fauna does not duplicate Core AI. Sheep breed targets are documented in SHEEP-BREEDS.md but not yet rendered. Species-specific audio candidates and licenses are documented in SOUND-SOURCES.md; the audio files are not yet bundled.
