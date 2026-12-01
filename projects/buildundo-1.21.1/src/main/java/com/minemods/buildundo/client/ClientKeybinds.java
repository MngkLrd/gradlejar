package com.minemods.buildundo.client;

import com.minemods.buildundo.BuildUndo;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = BuildUndo.MOD_ID, value = Dist.CLIENT)
public final class ClientKeybinds {
    private static final KeyMapping UNDO = new KeyMapping(
            "key.buildundo.undo",
            KeyConflictContext.IN_GAME,
            KeyModifier.CONTROL,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Z,
            "key.categories.buildundo"
    );
    private static final KeyMapping REDO = new KeyMapping(
            "key.buildundo.redo",
            KeyConflictContext.IN_GAME,
            KeyModifier.CONTROL,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_Y,
            "key.categories.buildundo"
    );

    private ClientKeybinds() {
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(UNDO);
        event.register(REDO);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getConnection() == null || minecraft.screen != null) {
            consumePendingClicks();
            return;
        }

        if (UNDO.consumeClick()) {
            ClientPacketListener connection = minecraft.getConnection();
            connection.sendCommand("buildundo undo");
        }
        if (REDO.consumeClick()) {
            ClientPacketListener connection = minecraft.getConnection();
            connection.sendCommand("buildundo redo");
        }
    }

    private static void consumePendingClicks() {
        while (UNDO.consumeClick()) {
            // Discard key presses while a screen is open or no world is active.
        }
        while (REDO.consumeClick()) {
            // Discard key presses while a screen is open or no world is active.
        }
    }
}
