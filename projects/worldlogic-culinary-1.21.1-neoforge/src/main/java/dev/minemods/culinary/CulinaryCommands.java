package dev.minemods.culinary;

import com.mojang.brigadier.CommandDispatcher;
import dev.minemods.culinary.api.CulinaryApi;
import dev.minemods.culinary.api.CulinaryApi.CuttingResult;
import dev.minemods.culinary.api.CulinaryApi.FoodProduct;
import dev.minemods.culinary.api.CulinaryApi.Preparation;
import dev.minemods.culinary.api.CulinaryApi.ProductKind;
import dev.minemods.culinary.gameplay.CookingPotRecipes;
import dev.minemods.culinary.gameplay.CulinaryFoodTransforms;
import dev.minemods.culinary.gameplay.CulinaryHeatSources;
import dev.minemods.culinary.registry.ModBlockEntities;
import dev.minemods.culinary.registry.ModBlocks;
import dev.minemods.culinary.registry.ModComponents;
import dev.minemods.culinary.registry.ModItems;
import dev.minemods.culinary.registry.ModMenus;
import dev.minemods.culinary.block.StoveBlock;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;
import dev.minemods.worldlogic.api.WorldLogicRecipes;
import net.minecraft.commands.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.Optional;

public final class CulinaryCommands {
    private static final ItemStack QA_PROVIDER_OUTPUT = new ItemStack(Items.COD);

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("worldlogic_culinary")
                .then(Commands.literal("qa")
                        .then(Commands.literal("core").executes(ctx -> core(ctx.getSource())))
                        .then(Commands.literal("cutting").executes(ctx -> cutting(ctx.getSource())))
                        .then(Commands.literal("product").executes(ctx -> product(ctx.getSource())))
                        .then(Commands.literal("recipes").executes(ctx -> recipes(ctx.getSource())))
                        .then(Commands.literal("stations").executes(ctx -> stations(ctx.getSource())))
                        .then(Commands.literal("cooking").executes(ctx -> cooking(ctx.getSource())))
                        .then(Commands.literal("heat").executes(ctx -> heat(ctx.getSource())))
                        .then(Commands.literal("skillet").executes(ctx -> skillet(ctx.getSource())))));
    }

    private static int core(CommandSourceStack source) {
        var capability = WorldLogicCapabilities.find(CulinaryApi.CAPABILITY, CulinaryApi.API_REVISION);
        var processing = WorldLogicCapabilities.find(WorldLogicRecipes.CAPABILITY, 0);
        if (capability.isEmpty() || processing.isEmpty()
                || processing.get().recipes().stream().noneMatch(r -> r.id().equals(WorldLogicCulinary.id("cut_cod")))
                || processing.get().recipes().stream().noneMatch(r -> r.id().equals(WorldLogicCulinary.id("cook_vegetable_soup")))) {
            throw new IllegalStateException("Culinary/Core capability or processing catalog contract missing");
        }
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_CORE_PASSED"), true);
        return 1;
    }

    private static int cutting(CommandSourceStack source) {
        ResourceLocation provider = WorldLogicCulinary.id("qa_cutting_provider");
        CulinaryApi.registerCuttingProvider(provider, (input, knife) -> {
            if (!input.is(Items.BARRIER)) return Optional.empty();
            input.shrink(1);
            knife.shrink(1);
            return Optional.of(new CuttingResult(WorldLogicCulinary.id("qa_cut"),
                    List.of(QA_PROVIDER_OUTPUT), 1));
        });
        boolean duplicate = CulinaryApi.registerCuttingProvider(provider, (input, knife) -> Optional.empty());
        ItemStack input = new ItemStack(Items.BARRIER);
        ItemStack knife = new ItemStack(Items.STICK);
        Optional<CuttingResult> preview = CulinaryApi.previewCut(input, knife);
        Optional<CuttingResult> builtIn = dev.minemods.culinary.gameplay.CuttingRecipes.find(new ItemStack(Items.COD));
        if (duplicate || preview.isEmpty() || builtIn.isEmpty()
                || input.getCount() != 1 || knife.getCount() != 1
                || QA_PROVIDER_OUTPUT.getCount() != 1 || preview.get().toolDamage() != 1
                || preview.get().outputs().getFirst().getItem() != Items.COD) {
            throw new IllegalStateException("Cutting provider isolation or built-in cutting recipe failed");
        }
        preview.get().outputs().getFirst().setCount(8);
        if (QA_PROVIDER_OUTPUT.getCount() != 1) throw new IllegalStateException("Provider output escaped by reference");
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_CUTTING_PASSED"), true);
        return 1;
    }

    private static int product(CommandSourceStack source) {
        ItemStack sourceIngredient = new ItemStack(Items.COD);
        ItemStack meal = CulinaryApi.withFoodComposition(new ItemStack(Items.COOKED_COD),
                List.of(sourceIngredient), 1, Preparation.COOKED, ProductKind.MEAL, WorldLogicCulinary.id("qa_meal"));
        sourceIngredient.setCount(8);
        Optional<FoodProduct> product = CulinaryApi.foodProduct(meal);
        if (product.isEmpty() || product.get().ingredients().getFirst().getCount() != 1
                || product.get().preparation() != Preparation.COOKED
                || product.get().category() != ProductKind.MEAL) {
            throw new IllegalStateException("Food provenance copy or metadata check failed");
        }
        ItemStack copy = meal.copy();
        if (copy.get(ModComponents.FOOD_COMPOSITION.get()) == null)
            throw new IllegalStateException("Food provenance component not copied");
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_PRODUCT_PASSED"), true);
        return 1;
    }

    private static int recipes(CommandSourceStack source) {
        List<WorldLogicRecipes.ProcessingRecipe> recipes = CulinaryRecipes.processing();
        if (recipes.size() < 9 || recipes.stream().anyMatch(recipe ->
                recipe.slots().stream().noneMatch(slot -> slot.role() == WorldLogicRecipes.Role.INPUT)
                        || recipe.slots().stream().noneMatch(slot -> slot.role() == WorldLogicRecipes.Role.OUTPUT)
                        || recipe.slots().stream().anyMatch(slot -> slot.role() == WorldLogicRecipes.Role.TOOL))) {
            throw new IllegalStateException("Processing catalog incomplete or advertises a fake knife");
        }
        if (ModItems.FISH_CHUNKS.get() == Items.COD)
            throw new IllegalStateException("Culinary ingredient registry not distinct");
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_RECIPES_PASSED"), true);
        return 1;
    }

    private static int stations(CommandSourceStack source) {
        if (ModBlocks.CUTTING_BOARD.get() == Blocks.AIR || ModBlocks.STOVE.get() == Blocks.AIR
                || ModBlocks.COOKING_POT.get() == Blocks.AIR || ModBlockEntities.CUTTING_BOARD.get() == null
                || ModBlockEntities.COOKING_POT.get() == null || ModMenus.COOKING_POT.get() == null) {
            throw new IllegalStateException("Culinary station registry incomplete");
        }
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_STATIONS_PASSED"), true);
        return 1;
    }

    private static int cooking(CommandSourceStack source) {
        SimpleContainer inventory = new SimpleContainer(7);
        inventory.setItem(0, new ItemStack(ModItems.CHOPPED_VEGETABLES.get()));
        inventory.setItem(1, new ItemStack(Items.POTATO));
        inventory.setItem(2, new ItemStack(Items.BEETROOT));
        Optional<CookingPotRecipes.Match> match = CookingPotRecipes.find(inventory);
        if (match.isEmpty() || !match.get().recipe().id().equals(WorldLogicCulinary.id("vegetable_soup"))) {
            throw new IllegalStateException("Cooking-pot recipe matching failed");
        }
        ItemStack output = CulinaryApi.withFoodComposition(match.get().recipe().output(),
                match.get().sourceStacks(inventory), 1, Preparation.COOKED, ProductKind.MEAL,
                match.get().recipe().id());
        if (CulinaryApi.foodProduct(output).isEmpty()) throw new IllegalStateException("Cooking did not preserve food provenance");
        match.get().consume(inventory);
        if (!inventory.getItem(0).isEmpty() || !inventory.getItem(1).isEmpty() || !inventory.getItem(2).isEmpty())
            throw new IllegalStateException("Cooking did not consume matched ingredients");
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_COOKING_PASSED"), true);
        return 1;
    }

    private static int heat(CommandSourceStack source) {
        boolean campfireLit = CulinaryHeatSources.isHeatSource(
                Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        boolean campfireOut = CulinaryHeatSources.isHeatSource(
                Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        boolean stoveLit = CulinaryHeatSources.isHeatSource(
                ModBlocks.STOVE.get().defaultBlockState().setValue(StoveBlock.LIT, true));
        if (!campfireLit || campfireOut || !stoveLit)
            throw new IllegalStateException("Heat-source detection failed");
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_HEAT_PASSED"), true);
        return 1;
    }

    private static int skillet(CommandSourceStack source) {
        if (CulinaryFoodTransforms.cook(new ItemStack(Items.COD)).filter(stack -> stack.is(Items.COOKED_COD)).isEmpty()
                || CulinaryFoodTransforms.cook(new ItemStack(Items.BEEF)).filter(stack -> stack.is(Items.COOKED_BEEF)).isEmpty()
                || CulinaryFoodTransforms.cook(new ItemStack(ModItems.FISH_CHUNKS.get()))
                        .filter(stack -> stack.is(ModItems.GRILLED_FISH.get())).isEmpty()) {
            throw new IllegalStateException("Skillet transformation table incomplete");
        }
        source.sendSuccess(() -> Component.literal("WORLDLOGIC_CULINARY_SKILLET_PASSED"), true);
        return 1;
    }

    private CulinaryCommands() {}
}
