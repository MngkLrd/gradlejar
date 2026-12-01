package com.kirill.screenshotmanager;
import com.kirill.screenshotmanager.client.StudioClient;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
@Mod("screenshotmanager")
public final class ScreenshotManagerMod {
    public ScreenshotManagerMod() {
        StudioClient.init(FMLJavaModLoadingContext.get().getModEventBus());
    }
}
