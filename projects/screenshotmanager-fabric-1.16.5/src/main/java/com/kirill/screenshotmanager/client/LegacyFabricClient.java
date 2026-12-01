package com.kirill.screenshotmanager.client;

import com.kirill.screenshotmanager.legacy.LegacyImageOps;
import java.io.File;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

public final class LegacyFabricClient implements ClientModInitializer {
    private boolean wasF2;
    private boolean wasOpen;
    private int captureDelay;
    private File previous;

    @Override public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient client) {
        long window = client.getWindow().getHandle();
        File directory = new File(client.runDirectory, "screenshots");
        boolean f2 = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_F2) == GLFW.GLFW_PRESS;
        if (f2 && !wasF2 && client.currentScreen == null) {
            previous = LegacyImageOps.latest(directory);
            captureDelay = 3;
        }
        wasF2 = f2;

        boolean open = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_O) == GLFW.GLFW_PRESS;
        if (open && !wasOpen && client.currentScreen == null) {
            File latest = LegacyImageOps.latest(directory);
            if (latest != null) client.openScreen(new LegacyPreviewScreen(latest));
        }
        wasOpen = open;

        if (captureDelay > 0 && --captureDelay == 0 && client.currentScreen == null) {
            File latest = LegacyImageOps.latest(directory);
            if (latest != null && (previous == null || !latest.equals(previous))) {
                client.openScreen(new LegacyPreviewScreen(latest));
            }
        }
    }
}
