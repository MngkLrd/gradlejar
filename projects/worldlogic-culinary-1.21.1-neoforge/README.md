# WorldLogic: Culinary

**Version:** 0.2.0  
**Target:** Minecraft 1.21.1 / NeoForge  
**Reference:** Farmer's Delight 1.3.4

Culinary is the shared food-preparation and cooking layer of WorldLogic. It owns preparation stations, cooking transformations and the provenance of food created by those transformations. It does not own knives, whole-catch mass, animal drops, crop systems, nutrition calculations or medical effects.

## Current implementation

- **Cutting board:** holds one ingredient, displays it in-world and processes it only when the player uses an item from the common `c:tools/knife` tag. Built-in recipes cover vanilla fish, vegetables, vanilla meat, herbs and fruit. Third-party providers can add species-specific transformations.
- **Stove:** a reusable heat source lit with flint and steel or a fire charge and extinguished with a shovel.
- **Cooking pot:** six ingredient slots, three water units, heat-source detection and a server-authoritative cooking timer. The initial recipe set includes vegetable soup, fish stew, meat stew and herbal broth. A bowl collects one finished serving.
- **Portable skillet:** cooks supported raw food when used on a heat source. The raw ingredient is held in the offhand while the skillet is used in the main hand, or vice versa.
- **Food provenance:** prepared food retains source ItemStacks, native data components, preparation type, product category and recipe identity through the Culinary data component.
- **Core integration:** Culinary registers its capability and processing descriptors through WorldLogic Core. It does not create a second capability or recipe registry.

## Cross-mod ownership

| System | Owner | Culinary contract |
|---|---|---|
| Knives | Primitive | Consumes `c:tools/knife`; does not register substitute knives |
| Whole fish, species, mass and edible yield | Aqua | Uses cutting-provider API; Culinary does not flatten Aqua fish into generic fish |
| Animal definitions and later drops | Fauna | Culinary accepts food ingredients after Fauna's drop contract is defined |
| Nutrition and ingestion | Metabolism | Reads Culinary food provenance; owns nutritional calculations |
| Medical herbs and effects | Trauma | Can provide herbs and consume prepared-ingredient metadata |
| Forage and fruit | Terrarian | Can add food items through common tags or a provider |

## Current scope boundary

This is the first playable preparation loop, not a claim of full Farmer's Delight parity. The wider recipe catalogue, data-driven recipe loading, additional cookware, crop processing, more meals and cross-mod drop recipes remain open. Farmer's Delight is the behavioral and visual reference; its assets and code are not copied.

## QA

The server QA scenario covers the Core contract, provider isolation, provenance, recipe descriptors, station registration, recipe matching, heat detection and skillet transformations.
