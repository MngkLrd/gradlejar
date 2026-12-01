package com.minemods.buildundo.proxy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.input.Keyboard;

@SideOnly(Side.CLIENT)
public final class ClientProxy extends CommonProxy {
 private static final KeyBinding UNDO=new KeyBinding("key.buildundo.undo",Keyboard.KEY_Z,"key.categories.buildundo");
 private static final KeyBinding REDO=new KeyBinding("key.buildundo.redo",Keyboard.KEY_Y,"key.categories.buildundo");
 @Override public void register(){ClientRegistry.registerKeyBinding(UNDO);ClientRegistry.registerKeyBinding(REDO);MinecraftForge.EVENT_BUS.register(this);}
 @SubscribeEvent public void onKey(InputEvent.KeyInputEvent e){Minecraft mc=Minecraft.getMinecraft();if(mc.player==null)return;boolean ctrl=Keyboard.isKeyDown(Keyboard.KEY_LCONTROL)||Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);if(ctrl&&UNDO.isPressed())mc.player.sendChatMessage("/buildundo undo");if(ctrl&&REDO.isPressed())mc.player.sendChatMessage("/buildundo redo");}
}
