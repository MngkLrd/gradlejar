# Farmer's Delight adaptation record

**Reference build:** Farmer's Delight 1.3.4  
**Target:** WorldLogic / Minecraft 1.21.1 / NeoForge

## Design direction

Farmer's Delight is the reference for the practical cooking loop, station behavior, recipe pacing and warm pixel-art presentation. Culinary is a WorldLogic-native implementation, not a code or asset port. Keep the familiar preparation workflow while respecting WorldLogic's existing ownership boundaries and preserving the source identity of ingredients.

## Implemented in 0.2.0

- Cutting board with an in-world ingredient display and common knife-tag integration.
- Built-in cutting for vanilla cod/salmon, vegetables, vanilla meat, herbs and fruit.
- External cutting-provider API for items owned by Aqua and other modules.
- Stove block with ignition, extinguishing, particles and heat-source state.
- Cooking pot with six ingredient slots, water storage, server-side progress and four initial recipes.
- Bowl collection for finished meals.
- Portable skillet with a timed cook/collect loop.
- Food provenance on prepared ingredients and meals.
- Core capability and processing-catalog registration.

## Ownership and integration boundaries

- Primitive supplies knives through `c:tools/knife`. Culinary must not add its own substitute knife.
- Aqua owns whole fish, species identity, mass and edible yield. Aqua-specific cutting must use a provider and retain its metadata.
- Fauna owns animal definitions and will own mob drops. Culinary should accept the resulting food items without duplicating drop logic.
- Metabolism owns BJU, micronutrients, digestion, nutrition quality and ingestion. Culinary only supplies source-ingredient provenance and preparation state.
- Trauma owns medical herbs and their effects.
- Terrarian owns forage and fruit generation.

Generic built-in meat cutting is deliberately limited to vanilla meat through `worldlogic_culinary:base_meats`. A new animal's meat must not be silently flattened into generic minced meat if its source species or yield matters.

## Remaining Farmer's Delight-inspired work

1. Broader recipe and meal catalogue, including data-driven recipes.
2. More cookware and preparation stations where they add a distinct gameplay loop.
3. Crop and ingredient processing, integrated with Terrarian rather than duplicated.
4. More complete ingredient compatibility and recipe tags for external modules.
5. Final texture and model pass against the established WorldLogic visual style.
6. Cross-mod recipes after Aqua, Fauna and Primitive finish their relevant item/drop contracts.

Do not mark full parity as complete until these systems have been implemented and tested.