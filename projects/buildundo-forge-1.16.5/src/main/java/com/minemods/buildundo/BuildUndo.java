package com.minemods.buildundo;

import com.minemods.buildundo.command.BuildUndoCommand;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.server.FMLServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@Mod(BuildUndo.MOD_ID)
@EventBusSubscriber(modid=BuildUndo.MOD_ID)
public final class BuildUndo {
 public static final String MOD_ID="buildundo";
 @SubscribeEvent public static void onServerStarting(FMLServerStartingEvent e){e.registerServerCommand(new BuildUndoCommand());}
}
