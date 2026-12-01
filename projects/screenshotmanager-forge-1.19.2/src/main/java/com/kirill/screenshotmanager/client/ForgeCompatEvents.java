package com.kirill.screenshotmanager.client;

import net.minecraftforge.event.TickEvent;

/** Adapts the legacy Forge render/client tick phases to the studio lifecycle. */
public final class ForgeCompatEvents {
    private ForgeCompatEvents() {}
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) StudioClient.tick();
    }
    public static void renderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) AdvancedCapture.beforeFrame();
        else StudioClient.afterFrame();
    }
}
