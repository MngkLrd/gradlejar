package dev.minemods.culinary;
import dev.minemods.culinary.api.CulinaryApi;
import dev.minemods.culinary.client.ClientBootstrap;
import dev.minemods.culinary.registry.ModBlockEntities;
import dev.minemods.culinary.registry.ModBlocks;
import dev.minemods.culinary.registry.ModComponents;
import dev.minemods.culinary.registry.ModCreativeTabs;
import dev.minemods.culinary.registry.ModItems;
import dev.minemods.culinary.registry.ModMenus;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;
import dev.minemods.worldlogic.api.WorldLogicRecipes;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod(WorldLogicCulinary.MOD_ID)
public final class WorldLogicCulinary {
    public static final String MOD_ID = "worldlogic_culinary";
    public WorldLogicCulinary(IEventBus modBus) {
        ModBlocks.BLOCKS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModComponents.COMPONENTS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        WorldLogicCapabilities.register(CulinaryApi.CAPABILITY, CulinaryApi.API_REVISION,
                "worldlogic", CulinaryApi.catalog());
        WorldLogicRecipes.registerProcessingProvider(id("processing"), CulinaryRecipes::processing);
        NeoForge.EVENT_BUS.addListener(CulinaryCommands::register);
        if (FMLEnvironment.dist == Dist.CLIENT) ClientBootstrap.register(modBus);
    }
    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(MOD_ID, path); }
}
