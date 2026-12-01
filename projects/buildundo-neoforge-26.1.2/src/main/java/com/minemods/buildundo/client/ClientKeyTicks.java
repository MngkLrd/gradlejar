package com.minemods.buildundo.client;
import com.minemods.buildundo.BuildUndo;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;
@EventBusSubscriber(modid=BuildUndo.MOD_ID,value=Dist.CLIENT)
public final class ClientKeyTicks{private static boolean ctrl(){long w=Minecraft.getInstance().getWindow().getWindow();return GLFW.glfwGetKey(w,GLFW.GLFW_KEY_LEFT_CONTROL)==GLFW.GLFW_PRESS||GLFW.glfwGetKey(w,GLFW.GLFW_KEY_RIGHT_CONTROL)==GLFW.GLFW_PRESS;}@SubscribeEvent public static void tick(ClientTickEvent.Post e){Minecraft m=Minecraft.getInstance();if(m.player==null||m.getConnection()==null||m.screen!=null){while(ClientKeyRegistration.UNDO.consumeClick()){}while(ClientKeyRegistration.REDO.consumeClick()){}return;}if(ClientKeyRegistration.UNDO.consumeClick()&&ctrl())m.getConnection().sendCommand("buildundo undo");if(ClientKeyRegistration.REDO.consumeClick()&&ctrl())m.getConnection().sendCommand("buildundo redo");}}
