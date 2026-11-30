package dev.minemods.riverweir;

import com.mojang.brigadier.CommandDispatcher;
import dev.minemods.riverweir.logic.WeirLogic;
import dev.minemods.riverweir.logic.WeirMath;
import dev.minemods.riverweir.logic.WeirTier;
import dev.minemods.riverweir.menu.WeirLayout;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;

public final class RiverWeirCommands {
    private RiverWeirCommands() {}

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("riverweir")
            .then(Commands.literal("qa")
                .then(Commands.literal("registry").executes(ctx -> registry(ctx.getSource())))
                .then(Commands.literal("recipes").executes(ctx -> recipes(ctx.getSource())))
                .then(Commands.literal("geometry").executes(ctx -> geometry(ctx.getSource())))
                .then(Commands.literal("storage").executes(ctx -> storage(ctx.getSource())))));
    }

    private static int pass(CommandSourceStack source, String token) {
        source.sendSuccess(() -> Component.literal(token), false);
        return 1;
    }

    private static int fail(CommandSourceStack source, String token, String reason) {
        source.sendFailure(Component.literal(token + ": " + reason));
        return 0;
    }

    private static boolean has(String namespace, String path) {
        return BuiltInRegistries.ITEM.containsKey(ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    private static int registry(CommandSourceStack source) {
        if (!ModList.get().isLoaded("tfc")) return fail(source, "RIVERWEIR_QA_REGISTRY_FAIL", "TFC is not loaded");
        if (BuiltInRegistries.BLOCK.getKey(RiverWeirMod.POST.get()).equals(ResourceLocation.fromNamespaceAndPath(RiverWeirMod.ID, "weir_post")) == false)
            return fail(source, "RIVERWEIR_QA_REGISTRY_FAIL", "weir_post block registration mismatch");
        if (BuiltInRegistries.BLOCK.getKey(RiverWeirMod.NET.get()).equals(ResourceLocation.fromNamespaceAndPath(RiverWeirMod.ID, "weir_net")) == false)
            return fail(source, "RIVERWEIR_QA_REGISTRY_FAIL", "weir_net block registration mismatch");
        if (!ResourceLocation.fromNamespaceAndPath(RiverWeirMod.ID, "weir_post").equals(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(RiverWeirMod.POST_BE.get())))\n            return fail(source, "RIVERWEIR_QA_REGISTRY_FAIL", "weir_post block entity registration mismatch");\n        if (!ResourceLocation.fromNamespaceAndPath(RiverWeirMod.ID, "weir").equals(BuiltInRegistries.MENU.getKey(RiverWeirMod.WEIR_MENU.get())))\n            return fail(source, "RIVERWEIR_QA_REGISTRY_FAIL", "weir menu registration mismatch");\n        if (!has(RiverWeirMod.ID, "net_roll") || !has(RiverWeirMod.ID, "bronze_net_roll")
            || !has(RiverWeirMod.ID, "iron_net_roll") || !has(RiverWeirMod.ID, "net_twine")
            || !BuiltInRegistries.FLUID.containsKey(ResourceLocation.fromNamespaceAndPath("tfc", "river_water"))
            || !has("tfc", "food/cod")
            || !BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.fromNamespaceAndPath("tfc", "cod")))
            return fail(source, "RIVERWEIR_QA_REGISTRY_FAIL", "required River Weir or TFC registry entry is missing");
        return pass(source, "RIVERWEIR_QA_REGISTRY_PASS");
    }

    private static int recipes(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        List<String> ids = List.of("net_roll", "bronze_net_roll", "iron_net_roll", "net_twine", "weir_post");
        for (String id : ids) {
            if (server.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(RiverWeirMod.ID, id)).isEmpty())
                return fail(source, "RIVERWEIR_QA_RECIPES_FAIL", "missing recipe " + id);
        }
        return pass(source, "RIVERWEIR_QA_RECIPES_PASS");
    }

    private static int geometry(CommandSourceStack source) {
        int rolls = WeirMath.requiredRolls(new int[]{3, 4, 6, 2, 1}, WeirLogic.PANEL_WIDTH, WeirTier.JUTE.panelHeight);
        boolean valid = rolls == 3
            && WeirTier.JUTE.maxSpan == 16 && WeirTier.JUTE.maxDepth == 6
            && WeirTier.BRONZE.maxSpan == 24 && WeirTier.BRONZE.maxDepth == 10
            && WeirTier.IRON.maxSpan == 32 && WeirTier.IRON.maxDepth == 16
            && WeirLayout.rows(2) == 1 && WeirLayout.rows(18) == 2 && WeirLayout.rows(27) == 3;
        return valid ? pass(source, "RIVERWEIR_QA_GEOMETRY_PASS")
            : fail(source, "RIVERWEIR_QA_GEOMETRY_FAIL", "tier or panel arithmetic mismatch");
    }

    private static int storage(CommandSourceStack source) {
        boolean valid = WeirTier.JUTE.storage == 2 && WeirTier.BRONZE.storage == 18 && WeirTier.IRON.storage == 27
            && WeirMath.salvageRolls(10, 0) == 10
            && WeirMath.salvageRolls(10, 20) == 7
            && WeirMath.salvageRolls(10, 50) == 5
            && WeirMath.salvageRolls(10, 80) == 0
            && WeirTier.JUTE.endurance < WeirTier.BRONZE.endurance
            && WeirTier.BRONZE.endurance < WeirTier.IRON.endurance;
        return valid ? pass(source, "RIVERWEIR_QA_STORAGE_PASS")
            : fail(source, "RIVERWEIR_QA_STORAGE_FAIL", "storage, endurance or salvage arithmetic mismatch");
    }
}
