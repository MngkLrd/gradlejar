package dev.fieldkit.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.fieldkit.FieldKit;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** Fabric client event registration for Minecraft 26.3's SDL key scancodes. */
public final class ClientRegistration {
    private static final KeyMapping.Category CATEGORY =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath(FieldKit.MOD_ID, "general"));
    public static final KeyMapping TOGGLE_HUD = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.fieldkit.toggle", InputConstants.KEY_H, CATEGORY));
    public static final KeyMapping MARK_POINT = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.fieldkit.mark", InputConstants.KEY_B, CATEGORY));
    public static final KeyMapping CLEAR_POINT = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.fieldkit.clear", InputConstants.KEY_N, CATEGORY));
    public static final KeyMapping COMPACT_MODE = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.fieldkit.compact", InputConstants.KEY_V, CATEGORY));

    private ClientRegistration() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientInput::onClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.clearWaypoint());
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
            Identifier.fromNamespaceAndPath(FieldKit.MOD_ID, "hud"),
            (graphics, tick) -> HudOverlay.render(graphics, tick));
    }
}
