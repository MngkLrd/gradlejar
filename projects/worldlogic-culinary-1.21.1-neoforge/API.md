# WorldLogic Culinary API

Target: Minecraft 1.21.1 / NeoForge. API v1 revision 0.

Capability: `worldlogic_culinary:culinary_processing`.

## Food provenance

`CulinaryApi.foodProduct(ItemStack)` returns an optional immutable `FoodProduct` view: product ID, product category, detached source ingredient ItemStacks, servings, preparation and recipe ID. Source stacks preserve their native data components. This is required for Aqua portions with variable species and edible-gram data.

`CulinaryApi.withFoodComposition(...)` attaches source provenance to a prepared output. It does not report ingestion or calculate nutrition, healing, hydration or stamina.

## Cutting providers

Register with `CulinaryApi.registerCuttingProvider(ResourceLocation providerId, CuttingProvider provider)`.

A provider receives copies of the input and knife and returns an optional `CuttingResult`. Preview must be pure: no input, tool, inventory, player, world or nutrition mutation. Provider IDs are unique. Runtime/linkage failures are isolated and logged once per provider.

The result contains detached output stacks, a namespaced recipe ID, tool durability cost and `preserveOutputMetadata`. Set the latter when output stacks already contain authoritative provider-owned food identity (for example Aqua mass-bearing fish portions). Culinary then does not wrap them in a generic provenance component.

Culinary owns board authorization, source consumption, output spawning and the one durability charge. A provider must never apply durability damage itself.

## Knife contract

The board consumes the common tag `c:tools/knife` (singular). Culinary registers no knife. Primitive or another legitimate tool addon owns actual knife items and contributes them to this tag. Swords, shears and arbitrary tools are not substitutes.

## Core and nutrition ownership

Culinary registers its capability through Core `WorldLogicCapabilities` and contributes descriptors through `WorldLogicRecipes.registerProcessingProvider`. It does not create a parallel catalog.

Aqua owns fish mass/species/yield. Metabolism owns calories, BJU, micronutrients, digestion, absorption, toxins, recovery and the single ingestion event. Culinary stores provenance only.
