# Culinary Integration API

**Capability:** `worldlogic:culinary_processing`  
**API version:** 1  
**Revision:** 0  
**Target:** Minecraft 1.21.1 / NeoForge

Culinary exposes food provenance and a safe extension point for cutting recipes. WorldLogic Core remains the owner of capability discovery and the shared read-only processing catalogue.

## Food provenance

`CulinaryApi.withFoodComposition(output, sourceIngredients, servings, preparation, category, recipeId)` attaches a `FoodComposition` data component to the output stack.

The component preserves:
- detached copies of the source ingredient ItemStacks, including their native data components;
- preparation state (`RAW`, `COOKED`, `DRIED`, `FERMENTED`, `SMOKED`);
- product category (`PREPARED_INGREDIENT`, `MEAL`, `PRESERVED_FOOD`);
- serving count and recipe identity.

Use `CulinaryApi.foodProduct(stack)` to read an immutable product view. The returned ingredient stacks are copies. Do not use this API as a nutrition calculator: Metabolism owns nutrition, digestion and ingestion.

## Cutting providers

Third-party mods can register a namespaced provider:

```java
CulinaryApi.registerCuttingProvider(providerId, (input, knife) -> {
    if (!input.is(YourItems.WHOLE_FISH.get())) return Optional.empty();

    // Build output stacks with species, size, yield and other source metadata.
    return Optional.of(new CulinaryApi.CuttingResult(
        YourMod.id("cut_whole_fish"),
        List.of(preparedFillet),
        1,
        true
    ));
});
```

Provider requirements:
1. Return `Optional.empty()` for items the provider does not own.
2. Treat the input and knife arguments as read-only preview copies.
3. Return detached output stacks.
4. Set `preserveOutputMetadata=true` only when the provider has already attached the required food provenance and domain-specific metadata.
5. Keep species, mass and edible yield in the owning mod's data; do not replace them with a generic Culinary item.

Culinary owns board authorization, input consumption, output spawning and one durability charge. `CulinaryApi.previewCut(input, knife)` is a pure query: it returns detached outputs and never consumes the input or damages the tool.

## Common tags

- `c:tools/knife`: tool items accepted by the cutting board. Culinary intentionally registers no knife item.
- `c:foods`: food ingredients accepted by Culinary stations and menus.
- `c:foods/vegetables`, `c:foods/meat`, `c:foods/fish`, `c:foods/herbs`, `c:foods/fruits`: interoperable food groups.

The internal `worldlogic_culinary:base_meats` tag limits generic built-in meat cutting to vanilla meat. New animal or fish items should use their owning mod's provider when species-specific yield matters.

## Stations

- Cutting board: one ingredient at a time; uses the common knife tag.
- Stove: heat source for cooking pot and skillet.
- Cooking pot: six input slots, up to three water units, heat required below the block, four initial meals.
- Skillet: timed cooking of supported vanilla and Culinary ingredients on a heat source.

## Ownership rules

Aqua owns whole-catch identity, mass and edible yield. Fauna owns animals and drops. Primitive owns knives. Metabolism owns nutrition and ingestion. Trauma owns medical effects. Terrarian owns forage and fruit. Culinary transforms food and preserves source information without duplicating those systems.
