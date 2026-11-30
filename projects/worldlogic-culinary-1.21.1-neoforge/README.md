# WorldLogic Culinary

WorldLogic food-preparation addon for Minecraft 1.21.1 / NeoForge 21.1.262. Requires WorldLogic Core 1.5.8+.

## Product boundaries

- Culinary owns preparation stations, preparation recipes, prepared-food provenance and serving.
- Aqua owns fish species, catch mass, edible yield and fish preparation metadata.
- Metabolism owns nutrient profiles, digestion, absorption, toxins, energy and the single ingestion event.
- Terrarian owns plants, fruit and forage.
- Trauma owns medical herbs and their effects.
- Primitive owns knives and tool durability. Culinary does not register substitute knives.

## Current foundation

- Core capability `worldlogic_culinary:culinary_processing` v1 rev0.
- Immutable food provenance with copied source ItemStacks and native data components.
- Optional third-party cutting-provider contract; providers return pure previews and Culinary owns the eventual transaction.
- Read-only processing descriptors published through Core's `worldlogic:field_processing`.
- Initial ingredient/meal registry and bilingual names.
- The common knife tag is exactly `c:tools/knife`; it is intentionally empty until a legitimate knife provider (Primitive or another addon) contributes items.

This foundation is not yet a playable Farmer's Delight replacement. Preparation stations, executable custom recipes, serving vessels, complete content breadth, original final art and in-game client validation remain in progress.

## Reference

Farmer's Delight 1.21.1 1.3.4 is the behavioral and visual reference. The implementation is an independent WorldLogic addon; upstream code/assets are not silently copied. See API.md and REFERENCE-ADAPTATION.md.
