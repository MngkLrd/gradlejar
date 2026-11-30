package dev.fieldkit.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.fieldkit.FieldKit;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

/** Fabric client event registration. */
public final class ClientRegistration {
    private static final String CATEGORY = "key.categories.fieldkit";
    public static final KeyMapping TOGGLE_HUD = KeyBindingHelper.registerKeyBinding(
        new KeyMapping("key.fieldkit.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY));
    public static final KeyMapping MARK_POINT = KeyBindingHelper.registerKeyBinding(
        new KeyMapping("key.fieldkit.mark", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY));
    public static final KeyMapping CLEAR_POINT = KeyBindingHelper.registerKeyBinding(
        new KeyMapping("key.fieldkit.clear", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CATEGORY));
    public static final KeyMapping COMPACT_MODE = KeyBindingHelper.registerKeyBinding(
        new KeyMapping("key.fieldkit.compact", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY));

    private ClientRegistration() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientInput::onClientTick);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.clearWaypoint());
        HudRenderCallback.EVENT.register((graphics, tick) -> HudOverlay.render(graphics));
    }
}
