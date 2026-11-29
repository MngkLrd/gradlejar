# Fauna species content API v1 revision 7
FaunaContent.KEY exposes immutable species, ecology and behavior declarations through typed Core discovery. `FaunaSpecies.all()/find(id)`, `FaunaEcologyPresets.all()/find(id)`, `FaunaBehaviorPresets.all()/find(id)` are the same authoritative addon configuration. Width/height are blocks, health/attack Minecraft points, speed vanilla movement attribute, follow range/territory/perception blocks, thermal [-1,1], moisture [0,1], lifecycle game days. Core groupLimit is local reproduction capacity, not literal group size.
Requires `worldlogic:fauna_ecology` v1 rev3 and `worldlogic:animations` v1 rev0. CoreFaunaBridge registers species, lifecycle and behavior in common setup. Core is authoritative for age, sex, needs, trust, fatigue, pregnancy, parent identity, population and behavior. Fauna uses derived synchronized sex (no persistence of this flag) and existing stage presentation cache. Clients do not query or simulate Core. Core snapshot/individual/behavior/habitat/population are authoritative.
Development only. Operator integration fixture exists, not executed. No runtime linkage verified.

`FaunaInteractionPresets` is exposed through FaunaContent and registered in Core `registerInteractions`. No duplicate social state. Runtime fixture checks actual `interactions` profile.

`FaunaMotionClips.attacks()/attack(species)` expose immutable original accepted-hit clips. `FaunaAnimationBridge` registers them on both sides; playback starts only after successful native melee, never on a rejected or juvenile hit. `FaunaClient` registers five actual model rigs; Core LivingAnimationMixin applies and restores layers. Core routine clips control forage/rest/rival/guard directly. No local playback state or extra damage. Rev0 lacks a per-species routine clip mapping; requested in #288.

Catalog now includes moose, European bison and African wild dog. Pack hunting is declared only for the wild dog, with a four-member cap. All new entries are registered via existing Core contracts.

Catalog now includes reindeer, saiga and snow leopard, totaling eleven species. Public contract shape unchanged. All new entries use Core ecology and animation.

Catalog now includes six new species, totaling seventeen. Public method signatures unchanged; two pack hunters and new prey links use existing Core profiles.
