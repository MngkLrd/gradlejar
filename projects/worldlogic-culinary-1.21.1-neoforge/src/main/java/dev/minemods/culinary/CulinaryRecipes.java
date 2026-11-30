package dev.minemods.culinary;

import dev.minemods.culinary.registry.ModItems;
import dev.minemods.worldlogic.api.WorldLogicRecipes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

public final class CulinaryRecipes {
    public static List<WorldLogicRecipes.ProcessingRecipe> processing() {
        return List.of(
                recipe("cut_cod", "worldlogic_culinary.processing.cut_cod",
                        inputs(Items.COD), output(ModItems.FISH_CHUNKS.get()),
                        "worldlogic_culinary.processing.place_on_board", "worldlogic_culinary.processing.use_knife"),
                recipe("cut_salmon", "worldlogic_culinary.processing.cut_salmon",
                        inputs(Items.SALMON), output(ModItems.FISH_CHUNKS.get()),
                        "worldlogic_culinary.processing.place_on_board", "worldlogic_culinary.processing.use_knife"),
                recipe("cut_vegetables", "worldlogic_culinary.processing.cut_vegetables",
                        inputs(Items.CARROT, Items.POTATO, Items.BEETROOT, Items.PUMPKIN), output(ModItems.CHOPPED_VEGETABLES.get()),
                        "worldlogic_culinary.processing.place_on_board", "worldlogic_culinary.processing.use_knife"),
                recipe("cut_meat", "worldlogic_culinary.processing.cut_meat",
                        inputs(Items.BEEF, Items.PORKCHOP, Items.CHICKEN, Items.MUTTON, Items.RABBIT), output(ModItems.MINCED_MEAT.get()),
                        "worldlogic_culinary.processing.place_on_board", "worldlogic_culinary.processing.use_knife"),
                recipe("cut_herbs", "worldlogic_culinary.processing.cut_herbs",
                        inputs(Items.KELP, Items.DRIED_KELP), output(ModItems.CHOPPED_HERBS.get()),
                        "worldlogic_culinary.processing.place_on_board", "worldlogic_culinary.processing.use_knife"),
                recipe("cut_fruit", "worldlogic_culinary.processing.cut_fruit",
                        inputs(Items.APPLE, Items.SWEET_BERRIES, Items.GLOW_BERRIES, Items.MELON_SLICE), output(ModItems.FRUIT_PIECES.get()),
                        "worldlogic_culinary.processing.place_on_board", "worldlogic_culinary.processing.use_knife"),
                recipe("cook_vegetable_soup", "worldlogic_culinary.processing.cook_vegetable_soup",
                        List.of(input(ModItems.CHOPPED_VEGETABLES.get()), input(Items.POTATO), input(Items.BEETROOT), support(Items.WATER_BUCKET)),
                        output(ModItems.VEGETABLE_SOUP.get()),
                        "worldlogic_culinary.processing.add_water", "worldlogic_culinary.processing.add_ingredients",
                        "worldlogic_culinary.processing.heat_pot", "worldlogic_culinary.processing.collect_with_bowl"),
                recipe("cook_fish_stew", "worldlogic_culinary.processing.cook_fish_stew",
                        List.of(input(ModItems.FISH_CHUNKS.get()), input(ModItems.CHOPPED_VEGETABLES.get()), input(Items.POTATO), support(Items.WATER_BUCKET)),
                        output(ModItems.FISH_STEW.get()),
                        "worldlogic_culinary.processing.add_water", "worldlogic_culinary.processing.add_ingredients",
                        "worldlogic_culinary.processing.heat_pot", "worldlogic_culinary.processing.collect_with_bowl"),
                recipe("cook_meat_stew", "worldlogic_culinary.processing.cook_meat_stew",
                        List.of(input(ModItems.MINCED_MEAT.get()), input(ModItems.CHOPPED_VEGETABLES.get()), input(Items.POTATO), support(Items.WATER_BUCKET)),
                        output(ModItems.MEAT_STEW.get()),
                        "worldlogic_culinary.processing.add_water", "worldlogic_culinary.processing.add_ingredients",
                        "worldlogic_culinary.processing.heat_pot", "worldlogic_culinary.processing.collect_with_bowl"),
                recipe("cook_herbal_broth", "worldlogic_culinary.processing.cook_herbal_broth",
                        List.of(input(ModItems.CHOPPED_HERBS.get()), input(Items.BROWN_MUSHROOM), input(Items.RED_MUSHROOM), support(Items.WATER_BUCKET)),
                        output(ModItems.HERBAL_BROTH.get()),
                        "worldlogic_culinary.processing.add_water", "worldlogic_culinary.processing.add_ingredients",
                        "worldlogic_culinary.processing.heat_pot", "worldlogic_culinary.processing.collect_with_bowl")
        );
    }

    private static WorldLogicRecipes.ProcessingRecipe recipe(String id, String title,
            List<WorldLogicRecipes.Slot> slots, List<WorldLogicRecipes.Slot> output, String... steps) {
        java.util.ArrayList<WorldLogicRecipes.Slot> all = new java.util.ArrayList<>(slots);
        all.addAll(output);
        return new WorldLogicRecipes.ProcessingRecipe(WorldLogicCulinary.id(id), title, all, List.of(steps));
    }

    private static List<WorldLogicRecipes.Slot> inputs(net.minecraft.world.item.Item... items) {
        return List.of(input(items));
    }

    private static List<WorldLogicRecipes.Slot> output(net.minecraft.world.item.Item item) {
        return List.of(new WorldLogicRecipes.Slot(WorldLogicRecipes.Role.OUTPUT, List.of(new ItemStack(item))));
    }

    private static WorldLogicRecipes.Slot input(net.minecraft.world.item.Item item) {
        return new WorldLogicRecipes.Slot(WorldLogicRecipes.Role.INPUT, List.of(new ItemStack(item)));
    }

    private static WorldLogicRecipes.Slot input(net.minecraft.world.item.Item... items) {
        return new WorldLogicRecipes.Slot(WorldLogicRecipes.Role.INPUT,
                java.util.Arrays.stream(items).map(ItemStack::new).toList());
    }

    private static WorldLogicRecipes.Slot support(net.minecraft.world.item.Item item) {
        return new WorldLogicRecipes.Slot(WorldLogicRecipes.Role.SUPPORT, List.of(new ItemStack(item)));
    }

    private CulinaryRecipes() {}
}
