package com.minemods.buildundo.fabric;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
public final class BuildUndoClient implements ClientModInitializer {
 @Override public void onInitializeClient(){
  KeyBinding undo=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.buildundo.undo",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_Z,"key.categories.buildundo"));
  KeyBinding redo=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.buildundo.redo",InputUtil.Type.KEYSYM,GLFW.GLFW_KEY_Y,"key.categories.buildundo"));
  ClientTickEvents.END_CLIENT_TICK.register(client->{if(client.player==null)return;long w=client.getWindow().getHandle();boolean ctrl=GLFW.glfwGetKey(w,GLFW.GLFW_KEY_LEFT_CONTROL)==GLFW.GLFW_PRESS||GLFW.glfwGetKey(w,GLFW.GLFW_KEY_RIGHT_CONTROL)==GLFW.GLFW_PRESS;if(ctrl&&undo.wasPressed())client.player.networkHandler.sendChatCommand("buildundo undo");if(ctrl&&redo.wasPressed())client.player.networkHandler.sendChatCommand("buildundo redo");});
 }
}
