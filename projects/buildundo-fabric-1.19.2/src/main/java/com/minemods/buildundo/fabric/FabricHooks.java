package com.minemods.buildundo.fabric;
import java.util.ArrayList;import java.util.List;
import com.mojang.brigadier.CommandDispatcher;import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.minemods.buildundo.history.UndoManager;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.BlockState;import net.minecraft.item.BlockItem;import net.minecraft.item.ItemStack;import net.minecraft.server.network.ServerPlayerEntity;import net.minecraft.server.world.ServerWorld;import net.minecraft.util.ActionResult;import net.minecraft.util.Hand;import net.minecraft.util.hit.BlockHitResult;import net.minecraft.util.math.BlockPos;import net.minecraft.world.World;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
public final class FabricHooks{
 private static final List<Pending> PENDING=new ArrayList<Pending>();
 private FabricHooks(){}
 public static void register(){
  UseBlockCallback.EVENT.register((player,world,hand,hit)->{if(world.isClient||!(player instanceof ServerPlayerEntity)||!(world instanceof ServerWorld))return ActionResult.PASS;ItemStack held=player.getStackInHand(hand);if(!(held.getItem() instanceof BlockItem))return ActionResult.PASS;BlockPos clicked=hit.getBlockPos();BlockPos target=world.getBlockState(clicked).isAir()?clicked:clicked.offset(hit.getSide());BlockState before=world.getBlockState(target);PENDING.add(new Pending((ServerPlayerEntity)player,(ServerWorld)world,target,before,held.copy(),player.getAbilities().creativeMode));return ActionResult.PASS;});
  ServerTickEvents.END_SERVER_TICK.register(server->process());
  ServerLifecycleEvents.SERVER_STOPPING.register(server->{PENDING.clear();UndoManager.clearAll();});
  ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->UndoManager.clear(handler.player.getUuid()));
  CommandRegistrationCallback.EVENT.register((dispatcher,registryAccess,environment)->registerCommands(dispatcher));
 }
 private static void process(){for(Pending p:PENDING){BlockState after=p.world.getBlockState(p.pos);if(after.equals(p.before)||after.isAir()||p.world.getBlockEntity(p.pos)!=null||!(p.item.getItem() instanceof BlockItem)||((BlockItem)p.item.getItem()).getBlock()!=after.getBlock())continue;ItemStack used=p.item.copy();used.setCount(1);UndoManager.record(p.player,new UndoManager.PlacementAction(p.world.getRegistryKey().getValue().toString(),p.pos,p.before,after,used,p.creative));}PENDING.clear();}
 private static void registerCommands(CommandDispatcher<ServerCommandSource> dispatcher){dispatcher.register(CommandManager.literal("buildundo")
  .then(CommandManager.literal("undo").executes(c->run(c.getSource(),true)))
  .then(CommandManager.literal("redo").executes(c->run(c.getSource(),false)))
  .then(CommandManager.literal("status").executes(c->{c.getSource().getPlayer();source.sendFeedback(()->Text.literal("Build Undo history is session-only."),false);return 1;}))
  .then(CommandManager.literal("selftest").requires(s->s.hasPermissionLevel(2)).executes(c->test(c.getSource()))));}
 private static int run(ServerCommandSource source,boolean undo)throws CommandSyntaxException{ServerPlayerEntity p=source.getPlayer();UndoManager.Result r=undo?UndoManager.undo(p):UndoManager.redo(p);if(r.success)source.sendFeedback(()->Text.literal(r.message),false);else source.sendError(Text.of(r.message));return r.success?1:0;}
 private static int test(ServerCommandSource source)throws CommandSyntaxException{ServerPlayerEntity p=source.getPlayer();UndoManager.Result r;try{r=UndoManager.selfTest(p);}catch(RuntimeException x){r=UndoManager.Result.fail("BUILD_UNDO_SELFTEST_FAILED: "+x.getMessage());}if(r.success)source.sendFeedback(()->Text.literal(r.message),false);else source.sendError(Text.of(r.message));return r.success?1:0;}
 private static final class Pending{final ServerPlayerEntity player;final ServerWorld world;final BlockPos pos;final BlockState before;final ItemStack item;final boolean creative;Pending(ServerPlayerEntity p,ServerWorld w,BlockPos pos,BlockState b,ItemStack i,boolean c){player=p;world=w;this.pos=pos;before=b;item=i;creative=c;}}
}
