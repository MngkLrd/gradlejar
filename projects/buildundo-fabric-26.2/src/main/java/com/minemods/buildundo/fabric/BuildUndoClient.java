package com.minemods.buildundo.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class BuildUndoClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("buildundo", "general"));
        KeyMapping undo = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.buildundo.undo", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, category));
        KeyMapping redo = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.buildundo.redo", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.getConnection() == null) {
                undo.consumeClick();
                redo.consumeClick();
                return;
            }
            long window = client.getWindow().getHandle();
            boolean control = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                    || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
            boolean undoPressed = undo.consumeClick();
            boolean redoPressed = redo.consumeClick();
            if (control && undoPressed) client.getConnection().sendCommand("buildundo undo");
            if (control && redoPressed) client.getConnection().sendCommand("buildundo redo");
        });
    }
}
