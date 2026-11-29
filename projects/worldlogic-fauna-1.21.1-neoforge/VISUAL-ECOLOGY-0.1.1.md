# Fauna visual and ecology iteration 0.1.1

This iteration is source-only. No JAR build or release was requested.

## Confirmed screenshot defects addressed in source

- African wild dog: removed the redundant rump cuboid. It was fully nested inside the body, creating coincident surfaces with no useful silhouette contribution.
- African wild dog: moved all four upper-leg pivots inward by 0.08 model pixels so their caps overlap the torso slightly instead of meeting it on an exactly coplanar plane.
- Blue wildebeest: inset the rump top face by 0.1 model pixels relative to the body top to eliminate the observed coplanar face.
- Wildebeest no longer maps ambient, hurt or death audio to cow calls. Spotted hyena no longer maps its calls to wolf howls. These are deliberately silent until species-specific assets are integrated; a wrong species call is worse than a missing one.

## Eye placement rule

FaunaEyePolicy now codifies the agreed threshold:
- FRONT for normal-sized animals and smaller, including wildebeest and African wild dog.
- LATERAL for very broad or exceptionally tall species (current examples: brown bear, European bison, moose and musk ox).

This is a policy/contract addition. It does not yet claim the final eye meshes have been repositioned in every baked model; per-rig eye anchors and their texture/render pass remain visual implementation work.

## Sound research and licensing

- Real wildebeest vocalizations: Freesound recordings by roubignolle, original recordings from Tanzania. A known redistributor documents CC BY 4.0 and source IDs 34699 and 35144. Attribution is required; confirm original file license metadata before shipping: https://goelsewhere.fyi/credits and https://freesound.org/people/roubignolle/sounds/34699/ ; https://freesound.org/people/roubignolle/sounds/35144/
- Spotted hyena: SFXMint "Spotted Hyena Laugh 02" and "Breathy Trailing Hyena Laugh 05", stated CC0 1.0, AI-generated/synthetic rather than field recordings: https://sfxmint.com/sounds/hyena-laugh-05
- African wild dog: SFXMint dog bark/growl/howl catalogue, stated CC0 1.0, synthetic. Select only after listening and confirming the vocal character is appropriate: https://sfxmint.com/sounds/animal-dog-bark and https://sfxmint.com/sounds/dog-howl-07

No third-party audio file has been copied into the mod yet. No audio is represented as integrated until the actual OGG assets, sound definitions, source/license manifest and in-game playback have been checked.

## Core boundary

Fauna only supplies species content and interaction hints. Vanilla prey perception, target selection, pack pursuit and attack outcomes are Core runtime responsibilities. Fauna must not add a parallel hunting AI. Current species prey hints include minecraft:sheep for both African wild dog and spotted hyena; if Core does not resolve vanilla entity prey types, this needs a Core-side request in the dedicated Core workstream.

## Remaining client QA

- Inspect all 17 baked rigs at front, side, rear and oblique angles.
- Verify eye placement visually for all 17 species; use lateral eyes only for the large-body exception above.
- Check every torso/shoulder/rump/neck and leg/shin/foot seam while rotating and walking, not just at rest.
- Recheck blue wildebeest and African wild dog under movement, shader lighting and close camera distances.
- Add and listen to licensed OGG assets before restoring species calls.
- Confirm sheep breed variants and default-mob spawn balancing as a separate fauna/worldgen pass.
