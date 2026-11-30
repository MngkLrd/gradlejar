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

Follow-up audit: the old atlases already painted pupils on both front and lateral faces. Extra eye cuboids reused those pixels and could create duplicate eyes or floating surfaces. Removed those overlays and corrected all 17 actual 128x128 PNG atlases in place. Front-policy animals retain their two front pupil texels only; the four lateral-policy animals retain both side pupils and no front pupils. Fur markings, UV layout, head pivots and geometry are preserved. Added an ImageIO-based resource test that checks the real pupil palette on each head face against FaunaEyePolicy. PNG round-trip checked; Minecraft visual validation and Gradle execution are still pending.

## Sound research and licensing

- Real wildebeest vocalizations: Freesound recordings by roubignolle, original recordings from Tanzania. A known redistributor documents CC BY 4.0 and source IDs 34699 and 35144. Attribution is required; confirm original file license metadata before shipping: https://goelsewhere.fyi/credits and https://freesound.org/people/roubignolle/sounds/34699/ ; https://freesound.org/people/roubignolle/sounds/35144/
- Spotted hyena: the British Library field recording "Spotted Hyaena (Crocuta crocuta) (W1CDR0000381 BD12).ogg", a 26-second whoop recorded by David Watts in Hluhluwe–Imfolozi Park on 20 January 1980. CC BY 4.0; attribution required: https://commons.wikimedia.org/wiki/File:Spotted_Hyaena_(Crocuta_crocuta)_(W1CDR0000381_BD12).ogg
- African wild dog: "Lycaon pictus hoo-sound.wav", recorded by Elsa Sandoval for Stichting Painted Dog Conservation on 27 January 2023 while dogs were feeding at a rehabilitation centre. CC BY-SA 4.0; attribution and share-alike apply: https://commons.wikimedia.org/wiki/File:Lycaon_pictus_hoo-sound.wav

No third-party audio file has been copied into the mod yet. Wildebeest and hyena remain silent rather than receiving an incorrect substitute; African wild dog ambient calls are now also silent rather than using a wolf howl. Generic wolf hurt/death sounds remain as a temporary canid injury fallback. Audio is not represented as integrated until the licensed files, sound definitions, attribution manifest and in-game playback have been checked.

## Core boundary

Fauna only supplies species content and interaction hints. Vanilla prey perception, target selection, pack pursuit and attack outcomes are Core runtime responsibilities. Fauna must not add a parallel hunting AI. Current species prey hints include minecraft:sheep for both African wild dog and spotted hyena; if Core does not resolve vanilla entity prey types, this needs a Core-side request in the dedicated Core workstream.

## Remaining client QA

- Inspect all 17 baked rigs at front, side, rear and oblique angles.
- Verify the corrected eye textures visually for all 17 species under front, three-quarter and lateral camera angles; confirm that muzzle geometry does not occlude the eyes.
- Check every torso/shoulder/rump/neck and leg/shin/foot seam while rotating and walking, not just at rest.
- Recheck blue wildebeest and African wild dog under movement, shader lighting and close camera distances.
- Add and listen to licensed OGG assets before restoring species calls.
- Confirm sheep breed variants and default-mob spawn balancing as a separate fauna/worldgen pass.

## Surface and joint clearance audit — corrective geometry pass

The previous uniform positive padding pass was discarded. This pass starts from the pre-padding 0.1.1 model source and changes only local face clearance. It samples neutral, 16 native gait phases, 9 head-look combinations and four REST blend weights, plus authored IDLE/FORAGE/GUARD/RIVAL poses. The audit checks exposed, same-facing coplanar face intersections and parent-chain volume continuity using oriented-box SAT.

For all 17 species the sampled result is zero exposed coplanar face intersections and zero parent-chain separations greater than 0.005 model pixels. Face insets are 0.02–0.16 model pixels and are encoded with negative CubeDeformation plus a half-offset base origin. This keeps the original box dimensions used by UV unwrapping unchanged; texture atlas pixels, UV rectangles, part pivots, child offsets and animation timing are not edited. Hidden internal volume intersection at articulated joints is intentional and necessary to keep moving parts connected; it is not an exposed/rendered overlap.

| Species | Cuboids | Poses | Inset faces | Maximum inset | Exposed coplanar | Joint gaps |
|---|---:|---:|---:|---:|---:|---:|
| red_deer | 28 | 46 | 25 | 0.06 | 0 | 0 |
| brown_bear | 22 | 38 | 30 | 0.06 | 0 | 0 |
| wild_boar | 25 | 46 | 25 | 0.04 | 0 | 0 |
| lynx | 26 | 38 | 31 | 0.08 | 0 | 0 |
| red_squirrel | 21 | 38 | 38 | 0.08 | 0 | 0 |
| moose | 30 | 46 | 18 | 0.06 | 0 | 0 |
| european_bison | 27 | 46 | 4 | 0.02 | 0 | 0 |
| african_wild_dog | 22 | 38 | 2 | 0.02 | 0 | 0 |
| reindeer | 27 | 46 | 25 | 0.06 | 0 | 0 |
| saiga | 24 | 46 | 20 | 0.06 | 0 | 0 |
| snow_leopard | 23 | 38 | 31 | 0.08 | 0 | 0 |
| badger | 20 | 38 | 29 | 0.06 | 0 | 0 |
| wolverine | 22 | 38 | 31 | 0.06 | 0 | 0 |
| musk_ox | 28 | 46 | 35 | 0.06 | 0 | 0 |
| lemming | 18 | 42 | 49 | 0.12 | 0 | 0 |
| wildebeest | 28 | 46 | 25 | 0.06 | 0 | 0 |
| spotted_hyena | 23 | 38 | 28 | 0.04 | 0 | 0 |

This remains a source-space geometric audit, not a substitute for NeoForge render review. The baked-model animation contract test and CI run are the next verification step.


### Baked-polygon correction

The client-side polygon audit identified one remaining exposed same-facing seam on the red deer head/neck joint. The head's lateral width is inset by 0.02 model pixels on each side with negative CubeDeformation; the neck is kept as the continuous outer surface. The head remains embedded in the neck at the joint, so this removes the coincident side faces without opening a gap. The correction preserves the original UV box dimensions and pivots.
