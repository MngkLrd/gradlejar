package com.kirill.screenshotmanager;

import com.kirill.screenshotmanager.client.LegacyClientHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

@Mod(modid = ScreenshotManagerMod.MOD_ID, name = "Screenshot Manager", version = "0.10.0",
     clientSideOnly = true, acceptedMinecraftVersions = "[1.12.2]")
public final class ScreenshotManagerMod {
    public static final String MOD_ID = "screenshotmanager";

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(new LegacyClientHandler());
    }
}
