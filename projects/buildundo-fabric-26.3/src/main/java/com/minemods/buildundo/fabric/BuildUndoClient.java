package com.minemods.buildundo.fabric;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
public final class BuildUndoClient implements ClientModInitializer{
 private boolean wasZ,wasY;
 @Override public void onInitializeClient(){ClientTickEvents.END_CLIENT_TICK.register(mc->{if(mc.player==null||mc.getConnection()==null){wasZ=false;wasY=false;return;}long w=mc.getWindow().getWindow();boolean ctrl=GLFW.glfwGetKey(w,GLFW.GLFW_KEY_LEFT_CONTROL)==GLFW.GLFW_PRESS||GLFW.glfwGetKey(w,GLFW.GLFW_KEY_RIGHT_CONTROL)==GLFW.GLFW_PRESS;boolean z=ctrl&&GLFW.glfwGetKey(w,GLFW.GLFW_KEY_Z)==GLFW.GLFW_PRESS;boolean y=ctrl&&GLFW.glfwGetKey(w,GLFW.GLFW_KEY_Y)==GLFW.GLFW_PRESS;if(z&&!wasZ)mc.getConnection().sendCommand("buildundo undo");if(y&&!wasY)mc.getConnection().sendCommand("buildundo redo");wasZ=z;wasY=y;});}
}
