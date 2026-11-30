package dev.minemods.riverweir.client;

import dev.minemods.riverweir.RiverWeirMod;
import dev.minemods.riverweir.menu.WeirScreen;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = RiverWeirMod.ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class RiverWeirClient {
    private RiverWeirClient() {}

    @SubscribeEvent
    public static void init(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(RiverWeirMod.NET.get(), RenderType.cutout());
            dev.minemods.riverweir.block.WeirNetBlock.setTensionListener(WeirTensionVisual::pulse);
        });
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(RiverWeirMod.WEIR_MENU.get(), WeirScreen::new);
    }
}
