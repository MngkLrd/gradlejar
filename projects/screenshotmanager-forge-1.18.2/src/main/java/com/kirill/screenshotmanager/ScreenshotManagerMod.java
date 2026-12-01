package com.kirill.screenshotmanager;

import com.kirill.screenshotmanager.client.StudioClient;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(ScreenshotManagerMod.MOD_ID)
public final class ScreenshotManagerMod {
    public static final String MOD_ID = "screenshotmanager";
    public ScreenshotManagerMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        StudioClient.init(modBus);
    }
}
