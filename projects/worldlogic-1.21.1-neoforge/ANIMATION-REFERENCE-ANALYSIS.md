# Animation library reference analysis

Inspection date: 2026-11-29. Minecraft target: 1.21.1. The two exact JARs supplied in the conversation were inspected by reading their mod metadata and public/private class signatures with `javap -p`. This was a bytecode-signature/API inspection, not a source-code port or a claim that the full original source was reviewed.

## 1. Player Animation Library 2.0.4

- Supplied file: `player-animation-lib-forge-2.0.4+1.21.1.jar`
- Metadata: mod id `playeranimator`, version `2.0.4`, license `MIT`.
- Relevant inspected classes: `dev.kosmx.playerAnim.api.layered.AnimationStack`, `IAnimation`, `ModifierLayer`, `KeyframeAnimationPlayer`.
- `AnimationStack` exposes ordered animation layers (including `addAnimLayer(priority, animation)` and `removeLayer`) and evaluates the resulting 3D transform through the stack.
- `ModifierLayer` exposes modifier registration/removal and animation replacement with fades. This is a useful separation between an action clip and modifiers applied around it.
- `KeyframeAnimationPlayer` owns playback tick/tick-delta, play state, speed, stop/play and first-person mode. Playback time is distinct from rendering and model-part binding.

## 2. Not Enough Animations 1.12.7

- Supplied file: `notenoughanimations-neoforge-1.12.7-mc1.21.1.jar`
- Metadata: mod id `notenoughanimations`, version `1.12.7`, license `tr7zw Protective License`.
- Relevant inspected classes: `dev.tr7zw.notenoughanimations.api.BasicAnimation`, `logic.AnimationProvider`, `logic.PlayerTransformer`, `versionless.animations.BodyPart`, plus `EatDrinkAnimation`, `ItemSwapAnimation`, `MapHoldingAnimation` and `CrawlingAnimation`.
- `BasicAnimation` exposes animation activity/enabled state, a body-part selection, a priority, and separate prepare/apply phases. The provider composes a collection of state-specific animations rather than treating every action as one full-body replacement.
- `PlayerTransformer` exposes interpolated body/head/yaw transforms and first-person state. The action classes demonstrate event/state-specific behavior for eating/drinking, held-item changes, maps and crawling.

## 3. Ideas adopted in WorldLogic Core

| Reference pattern | Core implementation |
|---|---|
| Ordered animation stack | Up to eight independent namespaced action channels per entity; one priority arbitration lane per channel |
| Modifier/fade layer | Smoothstep clip fades and outgoing/current cross-fades per channel |
| Per-action priority | Server action priority plus per-track local priority |
| Body-part masks | Each semantic `Track.bone` is an explicit mask; missing bones are untouched |
| Additive and replacement layers | `BlendMode.ADDITIVE` and `BlendMode.OVERRIDE`, with stable deterministic ordering |
| Playback time separate from render | Server tick playback replicated to tracking clients; render samples interpolate with partial tick |
| First-person mode | The same player-state sampler is used by hand rendering and third-person player model rendering |
| State-specific actions | Independent local layers for eating/drinking, blocking, bow/crossbow/spear, map, brush, spyglass/horn, crawling, attack follow-through and item swap |

Vanilla remains the base pose and the primary owner of player leg gait. Core layers secondary motion and action masks over that pose, then restores every modified model part after rendering. No action layer changes movement, hitboxes, AI, damage, stamina or server gameplay state.

## 4. License and implementation boundary

The Player Animation Library declares MIT, while Not Enough Animations declares the tr7zw Protective License. This project uses both as architectural references only. No class, method body, bytecode, asset, animation curve or implementation code is copied into WorldLogic; no runtime dependency is added. The Core engine, data structures, JSON parser, pose mixer, network protocol and state-driven player layers are independently authored. The inspected signatures support the architectural observations above, not a claim of behavioral equivalence with either library.

## 5. Remaining verification

Build Hub compilation and server-side QA do not certify rendered output. Client verification is still required for first-/third-person synchronization, eat/drink, blocking, bow/crossbow/spear, map, brush, crawling, item swap, walk/run blending, acceleration/braking/turns, jumping/falling/landing, animal action overlap, GUI scale and compatibility with EMF/OptiFine model replacements. Full IK and forced two-handed visual assembly are not implemented.
