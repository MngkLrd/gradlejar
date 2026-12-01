package com.minemods.buildundo.client;

import com.minemods.buildundo.BuildUndo;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = BuildUndo.MOD_ID, value = Dist.CLIENT)
public final class ClientKeyTicks {
    private ClientKeyTicks() {}
    private static boolean controlDown() {
        long window = Minecraft.getInstance().getWindow().getHandle();
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
    }
    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getConnection() == null || minecraft.screen != null) {
            ClientKeyRegistration.UNDO.consumeClick();
            ClientKeyRegistration.REDO.consumeClick();
            return;
        }
        boolean control = controlDown();
        boolean undo = ClientKeyRegistration.UNDO.consumeClick();
        boolean redo = ClientKeyRegistration.REDO.consumeClick();
        if (control && undo) minecraft.getConnection().sendCommand("buildundo undo");
        if (control && redo) minecraft.getConnection().sendCommand("buildundo redo");
    }
}
