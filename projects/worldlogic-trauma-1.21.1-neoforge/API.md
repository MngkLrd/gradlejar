# Trauma public integration (0.10.1)
API v1 revision 7. Server thread only; immutable snapshots. Trauma owns anatomy, wounds, fractures, organ function, bleeding, oxygen, pain, shock, diagnosed water illness and treatment. `TraumaApi.adminRestore(ServerPlayer)` is a trusted coordinator endpoint, not a player RPC; calling command must enforce operator permission. Returns false for null, off-thread, dead or spectator; clears own state, pending treatment/climbing, legacy frost and observations, flushes persistence and syncs; preserves archived death reports and does not restore peer state. Core 1.5.1 owns vanilla health and orchestration. Existing public status, physiology, illness, reportInjury, reportWaterIntake, fluidLossPointsPerSecond and physical contact queries retained. Clinical registry key `worldlogic_trauma:trauma_status`, version 1 rev7, exposes snapshots and admin reset through the same methods; legacy direct API remains.
Hydration #220: optional rev5 exact same-tick 250 mB quote + commit on washed-log preparation, clean quality required, no foreign NBT or drinking mutation; old provider/absence permits whole vanilla bottle fallback only. No claim of additional wound washing recipes. Terrarian #222: optional herb tags; no duplicate flora; mint actual ID wild_wild_mint mapped. Core #253: native client tab, dashboard, real tag-backed field processing descriptions and bilingual Patchouli. #239: physiology read by peers, no foreign state writes. Exact Core 1.5.1 artifact 15254721484; server/player/client tests and combined runtime evidence tracked separately.

## Revision 8: local wound state
`woundStatus(ServerPlayer, Zone)` returns an immutable contamination (0–100), infection and rinse/disinfection indications. Read-only; treatments remain server-authoritative item interactions. Existing revision 7 methods unchanged.

## Revision 9: bare-hand mining injury preview
`bareHandRisk(BlockState, ItemStack)` returns immutable material class, fraction of maximum main-arm HP and bleeding probability. Pure preview, not authorization or an injury command. Actual injury occurs once on completed server block destruction with an empty main hand. No foreign stamina or protection mutation.

## Revision 10: early medical preparation
`previewPreparation(ItemStack)` returns a defensive output copy, exact clean-water requirement (0 or 250 mB) and duration (80 ticks). Pure query only; actual processing validates heat, both hands, permission, and same-tick Hydration withdrawal on the server. Wooden flasks are medicinal containers, not foreign liquid vessels. Legacy extract IDs remain valid. No new Core/Hydration state owner.


## 0.10.1 damage routing fix (no public API revision)
Projectile anatomy uses the exact server-side `EntityHitResult` captured by NeoForge `ProjectileImpactEvent`; contact is consumed by projectile identity, victim UUID and same-tick validation. Left/right are relative to body yaw, not head/camera yaw. Centerline impacts map to torso rather than an arbitrary right limb. Melee fallback uses the attack ray or nearest approach surface. After Trauma accepts a hit, the supported post-attack invulnerability window is set to zero in LivingIncomingDamageEvent, after native immunity checks and before hurtServer installs the vanilla cooldown while the normal hurt animation, armor, shields and source immunity checks remain intact.


The 0.10.1 backing-health epsilon is restored at the end of the player tick, after `LivingEntity.hurt` has returned. This preserves projectile/melee success and hit feedback; the tiny temporary vanilla-health delta is not a second injury and is flushed before the next player tick.
