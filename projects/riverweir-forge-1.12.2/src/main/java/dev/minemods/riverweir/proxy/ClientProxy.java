package dev.minemods.riverweir.proxy;

import dev.minemods.riverweir.RiverWeirMod;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraftforge.client.model.ModelLoader;

public final class ClientProxy extends CommonProxy {
    @Override public void preInit() {
        register(Item.getItemFromBlock(RiverWeirMod.POST), "weir_post");
        register(RiverWeirMod.NET_TWINE, "net_twine");
        register(RiverWeirMod.NET_ROLL, "net_roll");
        register(RiverWeirMod.BRONZE_NET_ROLL, "bronze_net_roll");
        register(RiverWeirMod.IRON_NET_ROLL, "iron_net_roll");
    }

    private static void register(Item item, String name) {
        ModelLoader.setCustomModelResourceLocation(item, 0,
            new ModelResourceLocation(RiverWeirMod.ID + ":" + name, "inventory"));
    }
}
