package dev.minemods.culinary;

import dev.minemods.culinary.registry.ModItems;
import dev.minemods.worldlogic.api.WorldLogicRecipes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

public final class CulinaryRecipes {
    public static List<WorldLogicRecipes.ProcessingRecipe> processing() {
        return List.of(
                new WorldLogicRecipes.ProcessingRecipe(
                        WorldLogicCulinary.id("cut_cod"),
                        "worldlogic_culinary.processing.cut_cod",
                        List.of(
                                new WorldLogicRecipes.Slot(WorldLogicRecipes.Role.INPUT, List.of(new ItemStack(Items.COD))),
                                new WorldLogicRecipes.Slot(WorldLogicRecipes.Role.OUTPUT, List.of(new ItemStack(ModItems.FISH_CHUNKS.get())))
                        ),
                        List.of("worldlogic_culinary.processing.place_on_board",
                                "worldlogic_culinary.processing.use_knife")
                )
        );
    }

    private CulinaryRecipes() {}
}
