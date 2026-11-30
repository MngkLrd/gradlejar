package dev.fieldkit.client;

import dev.fieldkit.FieldKit;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Registers the controls and the HUD on the client mod event bus. */
@Mod.EventBusSubscriber(modid = FieldKit.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientRegistration {
    private static final String CATEGORY = "key.categories.fieldkit";
    public static final KeyMapping TOGGLE_HUD =
        new KeyMapping("key.fieldkit.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);
    public static final KeyMapping MARK_POINT =
        new KeyMapping("key.fieldkit.mark", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);
    public static final KeyMapping CLEAR_POINT =
        new KeyMapping("key.fieldkit.clear", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, CATEGORY);
    public static final KeyMapping COMPACT_MODE =
        new KeyMapping("key.fieldkit.compact", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);

    private ClientRegistration() {}

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_HUD);
        event.register(MARK_POINT);
        event.register(CLEAR_POINT);
        event.register(COMPACT_MODE);
    }

    @SubscribeEvent
    public static void registerOverlay(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("fieldkit_hud", (gui, graphics, partialTick, screenWidth, screenHeight) ->
            HudOverlay.render(graphics));
    }
}
