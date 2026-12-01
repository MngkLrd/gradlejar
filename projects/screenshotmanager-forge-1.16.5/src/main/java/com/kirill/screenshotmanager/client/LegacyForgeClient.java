package com.kirill.screenshotmanager.client;

import com.kirill.screenshotmanager.legacy.LegacyImageOps;
import java.io.File;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = "screenshotmanager", bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class LegacyForgeClient {
    private static int captureDelay;
    private static File previous;

    @SubscribeEvent
    public static void onKey(InputEvent.KeyInputEvent event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        Minecraft mc = Minecraft.getInstance();
        File directory = new File(mc.gameDirectory, "screenshots");
        if (event.getKey() == GLFW.GLFW_KEY_F2 && mc.screen == null) {
            previous = LegacyImageOps.latest(directory);
            captureDelay = 3;
        } else if (event.getKey() == GLFW.GLFW_KEY_O && mc.screen == null) {
            File latest = LegacyImageOps.latest(directory);
            if (latest != null) mc.setScreen(new LegacyPreviewScreen(latest));
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || captureDelay <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (--captureDelay == 0 && mc.screen == null) {
            File latest = LegacyImageOps.latest(new File(mc.gameDirectory, "screenshots"));
            if (latest != null && (previous == null || !latest.equals(previous))) {
                mc.setScreen(new LegacyPreviewScreen(latest));
            }
        }
    }
}
