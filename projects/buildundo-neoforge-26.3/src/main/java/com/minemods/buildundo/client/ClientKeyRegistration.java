package com.minemods.buildundo.client;
import com.minemods.buildundo.BuildUndo;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
@EventBusSubscriber(modid=BuildUndo.MOD_ID,value=Dist.CLIENT,bus=EventBusSubscriber.Bus.MOD)
public final class ClientKeyRegistration{public static final KeyMapping UNDO=new KeyMapping("key.buildundo.undo",InputConstants.KEY_Z,KeyMapping.Category.MISC);public static final KeyMapping REDO=new KeyMapping("key.buildundo.redo",InputConstants.KEY_Y,KeyMapping.Category.MISC);@SubscribeEvent public static void register(RegisterKeyMappingsEvent e){e.register(UNDO);e.register(REDO);}}
