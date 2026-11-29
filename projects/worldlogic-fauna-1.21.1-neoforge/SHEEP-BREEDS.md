# Vanilla sheep breed variants — visual specification

The breed pass will preserve the vanilla Sheep entity, its AI, breeding, wool dyeing and shearing. Breed selection is visual only and deterministic from the sheep UUID, so server and client render the same variant without adding a second sheep entity type.

## Selected breeds

| Breed | Distinctive visual traits to reproduce | Planned model treatment |
|---|---|---|
| Merino | Dense, fine, bright white/cream fleece; clean face; generally smooth/polled strains | Fuller, tighter fleece silhouette; subtle wool crimp texture; mostly white |
| Suffolk | Hornless; jet-black clean face and legs; dense white fleece | Black face/legs overlay, white wool, no horns |
| Jacob | White fleece with clear black patches; black eye patches/muzzle/ears; two or four horns | Patch-pattern wool texture; dark face markings; selectable 2- or 4-horn head |
| Racka | Long corkscrew horns; narrow head, woolly forelock; cream/white or black fleece | Distinct spiral horn geometry; longer forelock; cream/black fleece variants |
| Dorper | White body with black head and neck; short loose hair/wool mix; limited body spots | Black head/neck overlay; shorter, less bulky fleece; occasional small spots |

## Reference standards

- Merino: Australian Association of Stud Merino Breeders, white/cream fleece, defined crimp, density and clean face: https://merinos.com.au/the-merino/
- Suffolk: Suffolk Sheep Society breed points and black face/legs with white fleece: https://www.suffolksheep.org/breed/
- Jacob: Jacob Sheep Society standard, black patches and two/four horns: https://site.jacobsheepsociety.com/breed-standard/
- Racka: Racka Sheep Society, long spiral horns and cream/black fleece: https://rackasheep.com/the-breed/
- Dorper: Dorper Sheep Society standard, white body and black head/neck: https://www.dorper.com.au/breed-standards/

## Implementation constraints

- Do not replace EntityType.SHEEP or interfere with vanilla breeding, dyeing, shearing, drops or Core ecology.
- Breed selection must be deterministic on both sides and survive reloads; UUID-derived selection is acceptable for the first visual-only pass.
- Horns and markings must follow head animation and baby scaling. No floating parts or geometry that intersects the eyes.
- Keep the vanilla sheep's eye texture and face geometry; the Fauna eye-placement rule applies to Fauna-authored models, while vanilla sheep retain their own correct front-facing eyes.
- Breed textures and horns are not yet implemented in this branch; this document is the approved visual target for the next sheep pass.
