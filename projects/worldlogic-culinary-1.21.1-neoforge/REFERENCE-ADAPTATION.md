# Farmer's Delight reference and adaptation

Reference: Farmer's Delight 1.21.1, artifact version 1.3.4 (MIT License). The user-provided JAR and upstream 1.21 source were inspected for the cutting board, cooking pot, stove, portable skillet, recipes and item/block presentation.

Adaptation principles:
- Preserve the familiar preparation loop: place an ingredient, process it with a real knife, combine ingredients, heat cookware and collect a prepared result.
- Keep the cooking pot's six ingredient slots and water/heat requirements.
- Keep the skillet portable and durability-bearing; it is not a second placed block.
- Use the exact common item tag `c:tools/knife` (singular), also used by Farmer's Delight.
- Preserve third-party ingredient ItemStacks and their native data components, especially Aqua's species and edible grams.
- Do not copy upstream textures or source files as a default. Any future licensed reuse must preserve MIT notices and be explicit.

This is an adaptation record, not a feature-completeness claim. Full recipe breadth, serving/container behavior, client visuals and gameplay parity remain future work.
