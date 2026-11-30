package dev.fieldkit.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.fieldkit.FieldKit;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

public final class ClientRegistration {
    private static final KeyMapping.Category CATEGORY =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath(FieldKit.MOD_ID, "general"));
    public static final KeyMapping TOGGLE_HUD = new KeyMapping("key.fieldkit.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    public static final KeyMapping MARK_POINT = new KeyMapping("key.fieldkit.mark", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);
    public static final KeyMapping CLEAR_POINT = new KeyMapping("key.fieldkit.clear", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CATEGORY);
    public static final KeyMapping COMPACT_MODE = new KeyMapping("key.fieldkit.compact", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);
    private ClientRegistration() {}
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_HUD); event.register(MARK_POINT); event.register(CLEAR_POINT); event.register(COMPACT_MODE);
    }
    public static void registerOverlay(RegisterGuiLayersEvent event) {
        event.registerAboveAll(Identifier.fromNamespaceAndPath(FieldKit.MOD_ID, "hud"), HudOverlay::render);
    }
}