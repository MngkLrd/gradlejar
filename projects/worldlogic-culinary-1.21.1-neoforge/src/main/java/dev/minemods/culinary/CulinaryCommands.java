package dev.minemods.culinary;

import com.mojang.brigadier.CommandDispatcher;
import dev.minemods.culinary.api.CulinaryApi;
import dev.minemods.culinary.api.CulinaryApi.Preparation;
import dev.minemods.culinary.api.CulinaryApi.ProductKind;
import dev.minemods.culinary.api.CulinaryApi.CuttingResult;
import dev.minemods.culinary.api.CulinaryApi.FoodProduct;
import dev.minemods.culinary.registry.ModComponents;
import dev.minemods.culinary.registry.ModItems;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;
import dev.minemods.worldlogic.api.WorldLogicRecipes;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.Optional;

public final class CulinaryCommands {
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("worldlogic_culinary")
                .then(Commands.literal("qa")
                        .then(Commands.literal("core").executes(ctx -> core(ctx.getSource())))
                        .then(Commands.literal("cutting").executes(ctx -> cutting(ctx.getSource())))
                        .then(Commands.literal("product").executes(ctx -> product(ctx.getSource())))
                        .then(Commands.literal("recipes").executes(ctx -> recipes(ctx.getSource())))));
    }

    private static int core(CommandSourceStack source) {
        var capability = WorldLogicCapabilities.find(CulinaryApi.CAPABILITY, CulinaryApi.API_REVISION);
        var processing = WorldLogicCapabilities.find(WorldLogicRecipes.CAPABILITY, 0);
        if (capability.isEmpty() || processing.isEmpty()
                || processing.get().recipes().stream().noneMatch(r -> r.id().equals(WorldLogicCulinary.id("cut_cod")))) {
            throw new IllegalStateException("Culinary/Core capability contract missing");
        }
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_CORE_PASSED"), true);
        return 1;
    }

    private static int cutting(CommandSourceStack source) {
        ResourceLocation provider = WorldLogicCulinary.id("qa_cutting_provider");
        ItemStack providerOutput = new ItemStack(Items.COD);
        boolean first = CulinaryApi.registerCuttingProvider(provider, (input, knife) -> {
            input.shrink(1);
            knife.setDamageValue(7);
            return Optional.of(new CuttingResult(WorldLogicCulinary.id("qa_cut"),
                    List.of(providerOutput), 1));
        });
        boolean duplicate = CulinaryApi.registerCuttingProvider(provider, (input, knife) -> Optional.empty());
        ItemStack input = new ItemStack(Items.SALMON);
        ItemStack knife = new ItemStack(Items.IRON_SWORD);
        Optional<CuttingResult> preview = CulinaryApi.previewCut(input, knife);
        if (!first || duplicate || preview.isEmpty() || input.getCount() != 1 || knife.getDamageValue() != 0
                || providerOutput.getCount() != 1 || preview.get().toolDamage() != 1
                || preview.get().outputs().getFirst().getItem() != Items.COD) {
            throw new IllegalStateException("Cutting provider isolation or detached preview failed");
        }
        ItemStack returned = preview.get().outputs().getFirst();
        returned.setCount(8);
        if (providerOutput.getCount() != 1) {
            throw new IllegalStateException("Provider output escaped by reference");
        }
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_CUTTING_PASSED"), true);
        return 1;
    }

    private static int product(CommandSourceStack source) {
        ItemStack sourceIngredient = new ItemStack(Items.COD);
        ItemStack meal = CulinaryApi.withFoodComposition(new ItemStack(Items.COOKED_COD),
                List.of(sourceIngredient), 1, Preparation.COOKED, ProductKind.MEAL,
                WorldLogicCulinary.id("qa_meal"));
        sourceIngredient.setCount(8);
        Optional<FoodProduct> product = CulinaryApi.foodProduct(meal);
        if (product.isEmpty() || product.get().ingredients().getFirst().getCount() != 1
                || product.get().preparation() != Preparation.COOKED
                || product.get().category() != ProductKind.MEAL) {
            throw new IllegalStateException("Food provenance copy or metadata check failed");
        }
        ItemStack copy = meal.copy();
        if (copy.get(ModComponents.FOOD_COMPOSITION.get()) == null) {
            throw new IllegalStateException("Food provenance component not copied");
        }
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_PRODUCT_PASSED"), true);
        return 1;
    }

    private static int recipes(CommandSourceStack source) {
        List<WorldLogicRecipes.ProcessingRecipe> recipes = CulinaryRecipes.processing();
        if (recipes.size() != 1 || recipes.getFirst().slots().stream().noneMatch(s -> s.role() == WorldLogicRecipes.Role.INPUT)
                || recipes.getFirst().slots().stream().noneMatch(s -> s.role() == WorldLogicRecipes.Role.OUTPUT)
                || recipes.getFirst().slots().stream().anyMatch(s -> s.role() == WorldLogicRecipes.Role.TOOL)) {
            throw new IllegalStateException("Processing recipe catalogue invalid or advertises a fake knife");
        }
        if (ModItems.FISH_CHUNKS.get() == Items.COD) {
            throw new IllegalStateException("Culinary ingredient registry not distinct");
        }
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_RECIPES_PASSED"), true);
        return 1;
    }

    private CulinaryCommands() {}
}
