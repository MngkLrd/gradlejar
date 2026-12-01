package com.minemods.buildundo.event;
import com.minemods.buildundo.BuildUndo;import com.minemods.buildundo.command.BuildUndoCommand;import net.minecraftforge.fml.common.Mod;import net.minecraftforge.fml.event.server.FMLServerStartingEvent;import net.minecraftforge.eventbus.api.SubscribeEvent;
@Mod.EventBusSubscriber(modid=BuildUndo.MOD_ID) public final class ServerCommands{@SubscribeEvent public static void start(FMLServerStartingEvent e){e.registerServerCommand(new BuildUndoCommand());}}
