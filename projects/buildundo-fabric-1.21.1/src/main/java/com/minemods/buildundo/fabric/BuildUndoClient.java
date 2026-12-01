package com.minemods.buildundo.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class BuildUndoClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyBinding undo = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildundo.undo", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.buildundo"));
        KeyBinding redo = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.buildundo.redo", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Y, "key.categories.buildundo"));

        ClientTickEvents.END_CLIENT_TICK.register((MinecraftClient client) -> {
            if (client.player == null) {
                undo.wasPressed();
                redo.wasPressed();
                return;
            }
            long window = client.getWindow().getHandle();
            boolean control = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                    || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
            boolean undoPressed = undo.wasPressed();
            boolean redoPressed = redo.wasPressed();
            if (control && undoPressed) client.player.networkHandler.sendChatCommand("buildundo undo");
            if (control && redoPressed) client.player.networkHandler.sendChatCommand("buildundo redo");
        });
    }
}
