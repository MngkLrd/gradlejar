package dev.minemods.riverweir.command;

import dev.minemods.riverweir.RiverWeirMod;
import dev.minemods.riverweir.logic.WeirMath;
import dev.minemods.riverweir.logic.WeirTier;
import net.minecraft.block.Block;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.Loader;

public final class CommandRiverWeirQA extends CommandBase {
    @Override public String getName() { return "riverweir"; }
    @Override public String getUsage(ICommandSender sender) { return "/riverweir qa <registry|recipes|geometry|storage>"; }
    @Override public int getRequiredPermissionLevel() { return 0; }

    @Override public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 2 || !"qa".equalsIgnoreCase(args[0])) throw new WrongUsageException(getUsage(sender));
        String token;
        switch (args[1].toLowerCase()) {
            case "registry":
                token = registry() ? "RIVERWEIR_QA_REGISTRY_PASS" : "RIVERWEIR_QA_REGISTRY_FAIL";
                break;
            case "recipes":
                token = recipes() ? "RIVERWEIR_QA_RECIPES_PASS" : "RIVERWEIR_QA_RECIPES_FAIL";
                break;
            case "geometry":
                token = geometry() ? "RIVERWEIR_QA_GEOMETRY_PASS" : "RIVERWEIR_QA_GEOMETRY_FAIL";
                break;
            case "storage":
                token = storage() ? "RIVERWEIR_QA_STORAGE_PASS" : "RIVERWEIR_QA_STORAGE_FAIL";
                break;
            default:
                throw new WrongUsageException(getUsage(sender));
        }
        sender.sendMessage(new TextComponentString(token));
        if (token.endsWith("_FAIL")) throw new CommandException(token);
    }

    private static boolean registry() {
        return Loader.isModLoaded("tfc")
            && Block.REGISTRY.getObject(new ResourceLocation("tfc", "fresh_water")) != null
            && Item.getByNameOrId("tfc:crop/product/jute_net") != null
            && RiverWeirMod.POST != null && RiverWeirMod.NET_JUTE != null
            && RiverWeirMod.NET_BRONZE != null && RiverWeirMod.NET_IRON != null
            && RiverWeirMod.NET_ROLL != null && RiverWeirMod.BRONZE_NET_ROLL != null
            && RiverWeirMod.IRON_NET_ROLL != null && RiverWeirMod.NET_TWINE != null;
    }

    private static boolean recipes() {
        String[] ids = {"net_roll", "bronze_net_roll", "iron_net_roll", "net_twine", "weir_post"};
        for (String id : ids) {
            if (CraftingManager.REGISTRY.getObject(new ResourceLocation(RiverWeirMod.ID, id)) == null) return false;
        }
        return true;
    }

    private static boolean geometry() {
        return WeirMath.requiredRolls(new int[]{3, 4, 6, 2, 1}, 4, 3) == 3
            && WeirTier.JUTE.maxSpan == 16 && WeirTier.JUTE.maxDepth == 6
            && WeirTier.BRONZE.maxSpan == 24 && WeirTier.BRONZE.maxDepth == 10
            && WeirTier.IRON.maxSpan == 32 && WeirTier.IRON.maxDepth == 16;
    }

    private static boolean storage() {
        return WeirTier.JUTE.storage == 2 && WeirTier.BRONZE.storage == 18 && WeirTier.IRON.storage == 27
            && WeirMath.salvageRolls(10, 0) == 10 && WeirMath.salvageRolls(10, 20) == 7
            && WeirMath.salvageRolls(10, 50) == 5 && WeirMath.salvageRolls(10, 80) == 0;
    }
}
