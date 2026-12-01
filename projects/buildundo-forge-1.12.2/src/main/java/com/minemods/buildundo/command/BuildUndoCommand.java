package com.minemods.buildundo.command;

import com.minemods.buildundo.history.UndoManager;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;

public final class BuildUndoCommand extends CommandBase {
 @Override public String getName(){return "buildundo";}
 @Override public String getUsage(ICommandSender sender){return "/buildundo <undo|redo|status|selftest>";}
 @Override public int getRequiredPermissionLevel(){return 0;}
 @Override public void execute(MinecraftServer server,ICommandSender sender,String[] args)throws CommandException{EntityPlayerMP p=getCommandSenderAsPlayer(sender);if(args.length==0)throw new WrongUsageException(getUsage(sender));String action=args[0].toLowerCase();if("undo".equals(action)||"redo".equals(action)){UndoManager.Result r="undo".equals(action)?UndoManager.undo(p):UndoManager.redo(p);sender.sendMessage(new TextComponentString(r.message));if(!r.success)throw new CommandException(r.message);return;}if("status".equals(action)){sender.sendMessage(new TextComponentString("Build Undo history is session-only."));return;}if("selftest".equals(action)){UndoManager.Result r=UndoManager.selfTest(p);sender.sendMessage(new TextComponentString(r.message));if(!r.success)throw new CommandException(r.message);return;}throw new WrongUsageException(getUsage(sender));}
}
