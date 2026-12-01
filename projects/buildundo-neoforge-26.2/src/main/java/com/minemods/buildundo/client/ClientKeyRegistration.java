package com.minemods.buildundo.client;

import com.minemods.buildundo.BuildUndo;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

@EventBusSubscriber(modid = BuildUndo.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ClientKeyRegistration {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(BuildUndo.MOD_ID, "general"));
    public static final KeyMapping UNDO = new KeyMapping("key.buildundo.undo", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, CATEGORY);
    public static final KeyMapping REDO = new KeyMapping("key.buildundo.redo", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, CATEGORY);
    private ClientKeyRegistration() {}
    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(UNDO);
        event.register(REDO);
    }
}
