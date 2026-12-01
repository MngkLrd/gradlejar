package com.kirill.screenshotmanager.client;

import com.kirill.screenshotmanager.legacy.LegacyImageOps;
import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;

public final class LegacyClientHandler {
    private boolean wasF2;
    private boolean wasOpen;
    private int captureDelay;
    private File previous;

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        boolean f2 = Keyboard.isKeyDown(Keyboard.KEY_F2);
        File directory = new File(mc.mcDataDir, "screenshots");
        if (f2 && !wasF2 && mc.currentScreen == null) {
            previous = LegacyImageOps.latest(directory);
            captureDelay = 3;
        }
        wasF2 = f2;

        boolean open = Keyboard.isKeyDown(Keyboard.KEY_O);
        if (open && !wasOpen && mc.currentScreen == null) {
            File latest = LegacyImageOps.latest(directory);
            if (latest != null) mc.displayGuiScreen(new LegacyPreviewScreen(latest));
        }
        wasOpen = open;

        if (captureDelay > 0 && --captureDelay == 0 && mc.currentScreen == null) {
            File latest = LegacyImageOps.latest(directory);
            if (latest != null && (previous == null || !latest.equals(previous))) {
                mc.displayGuiScreen(new LegacyPreviewScreen(latest));
            }
        }
    }
}
