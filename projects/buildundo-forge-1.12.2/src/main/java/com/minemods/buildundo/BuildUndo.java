package com.minemods.buildundo;

import com.minemods.buildundo.command.BuildUndoCommand;
import com.minemods.buildundo.proxy.CommonProxy;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;

@Mod(modid=BuildUndo.MOD_ID,name="Build Undo",version="0.1.0",acceptedMinecraftVersions="[1.12.2]")
public final class BuildUndo {
 public static final String MOD_ID="buildundo";
 @SidedProxy(clientSide="com.minemods.buildundo.proxy.ClientProxy",serverSide="com.minemods.buildundo.proxy.CommonProxy")
 public static CommonProxy proxy;
 @Mod.EventHandler public void preInit(FMLPreInitializationEvent e){proxy.register();}
 @Mod.EventHandler public void serverStarting(FMLServerStartingEvent e){e.registerServerCommand(new BuildUndoCommand());}
}
