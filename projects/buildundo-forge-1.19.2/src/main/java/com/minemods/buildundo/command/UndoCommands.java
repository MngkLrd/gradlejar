package com.minemods.buildundo.command;
import com.minemods.buildundo.BuildUndo;
import com.minemods.buildundo.history.UndoManager;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.RegisterCommandsEvent;
@Mod.EventBusSubscriber(modid=BuildUndo.MOD_ID)
public final class UndoCommands{
 private UndoCommands(){}
 @SubscribeEvent public static void onRegisterCommands(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("buildundo")
   .then(Commands.literal("undo").executes(c->run(c.getSource(),true)))
   .then(Commands.literal("redo").executes(c->run(c.getSource(),false)))
   .then(Commands.literal("status").executes(c->status(c.getSource())))
   .then(Commands.literal("selftest").requires(s->s.hasPermission(2)).executes(c->test(c.getSource()))));
 }
 private static int run(CommandSourceStack s,boolean undo)throws CommandSyntaxException{ServerPlayer p=s.getPlayerOrException();UndoManager.Result r=undo?UndoManager.undo(p):UndoManager.redo(p);if(r.success)s.sendSuccess(()->Component.literal(r.message),false);else s.sendFailure(Component.literal(r.message));return r.success?1:0;}
 private static int status(CommandSourceStack s)throws CommandSyntaxException{s.getPlayerOrException();s.sendSuccess(()->Component.literal("Build Undo history is session-only."),false);return 1;}
 private static int test(CommandSourceStack s)throws CommandSyntaxException{ServerPlayer p=s.getPlayerOrException();UndoManager.Result r;try{r=UndoManager.selfTest(p);}catch(RuntimeException x){r=UndoManager.Result.fail("BUILD_UNDO_SELFTEST_FAILED: "+x.getMessage());}if(r.success)s.sendSuccess(@@RESULT@@,false);else s.sendFailure(Component.literal(r.message));return r.success?1:0;}
}
