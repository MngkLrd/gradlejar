package com.minemods.buildundo.fabric;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class BuildUndoClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("buildundo", "general"));
        KeyMapping undo = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.buildundo.undo", InputConstants.KEY_Z, category));
        KeyMapping redo = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.buildundo.redo", InputConstants.KEY_Y, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.getConnection() == null) {
                undo.consumeClick();
                redo.consumeClick();
                return;
            }
            boolean control = InputConstants.isKeyDown(InputConstants.KEY_LCONTROL)
                    || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
            boolean undoPressed = undo.consumeClick();
            boolean redoPressed = redo.consumeClick();
            if (control && undoPressed) client.getConnection().sendCommand("buildundo undo");
            if (control && redoPressed) client.getConnection().sendCommand("buildundo redo");
        });
    }
}
