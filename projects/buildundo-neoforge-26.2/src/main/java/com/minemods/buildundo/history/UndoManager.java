package com.minemods.buildundo.history;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
public final class UndoManager {
 public static final int MAX_HISTORY=50;
 private static final double MAX_DISTANCE_SQUARED=4096.0;
 private static final Map<UUID,History> HISTORIES=new HashMap<>();
 private UndoManager(){}
 public static void record(ServerPlayer p,PlacementAction a){History h=HISTORIES.computeIfAbsent(p.getUUID(),k->new History());h.undo.addLast(a);while(h.undo.size()>MAX_HISTORY)h.undo.removeFirst();h.redo.clear();}
 public static Result undo(ServerPlayer p){return transfer(p,true);}
 public static Result redo(ServerPlayer p){return transfer(p,false);}
 public static void clear(UUID id){HISTORIES.remove(id);}
 private static Result transfer(ServerPlayer p,boolean undo){
  History h=HISTORIES.get(p.getUUID());if(h==null)return Result.fail(undo?"Nothing to undo.":"Nothing to redo.");
  Deque<PlacementAction> src=undo?h.undo:h.redo,dst=undo?h.redo:h.undo;PlacementAction a=src.peekLast();
  if(a==null)return Result.fail(undo?"Nothing to undo.":"Nothing to redo.");
  ServerLevel level=p.serverLevel();if(!level.dimension().equals(a.dimension))return Result.fail("Return to the original dimension first.");
  BlockPos pos=a.pos;if(!level.hasChunkAt(pos))return Result.fail("The affected chunk is not loaded.");
  if(p.distanceToSqr(pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5)>MAX_DISTANCE_SQUARED)return Result.fail("Move within 64 blocks of the placement first.");
  if(level.getBlockEntity(pos)!=null)return Result.fail("This position now contains a block entity.");
  BlockState expected=undo?a.after:a.before;if(!level.getBlockState(pos).equals(expected))return Result.fail("The block changed after placement; history was kept unchanged.");
  boolean consumed=false;if(!undo&&!a.creative){if(!consumeOne(p,a.item))return Result.fail("You need the original block item to redo this placement.");consumed=true;}
  if(!level.setBlock(pos,undo?a.before:a.after,3)){if(consumed)giveItem(p,a.item);return Result.fail("Minecraft refused the block update.");}
  if(undo&&!a.creative)giveItem(p,a.item);src.removeLast();dst.addLast(a);p.getInventory().setChanged();p.containerMenu.broadcastChanges();
  return Result.ok(undo?"Undid the last block placement.":"Redid the last block placement.");
 }
 private static boolean consumeOne(ServerPlayer p,ItemStack required){for(int i=0;i<36;i++){ItemStack s=p.getInventory().getItem(i);if(!s.isEmpty()&&ItemStack.isSameItemSameComponents(s,required)){s.shrink(1);p.getInventory().setItem(i,s);return true;}}return false;}
 private static void giveItem(ServerPlayer p,ItemStack original){ItemStack s=original.copy();s.setCount(1);if(!p.getInventory().add(s)&&!s.isEmpty())p.drop(s,false);}
 public static Result selfTest(ServerPlayer p){
  ServerLevel l=p.serverLevel();BlockPos pos=p.blockPosition().offset(0,4,0);BlockState before=l.getBlockState(pos),after=Blocks.OAK_PLANKS.defaultBlockState();int initial=count(p,Items.OAK_PLANKS);clear(p.getUUID());
  l.setBlock(pos,after,3);record(p,new PlacementAction(l.dimension(),pos,before,after,new ItemStack(Items.OAK_PLANKS),false));
  Result u=undo(p);require(u.success&&l.getBlockState(pos).equals(before),"Undo did not restore original state");require(count(p,Items.OAK_PLANKS)==initial+1,"Undo did not refund exactly one block");
  Result r=redo(p);require(r.success&&l.getBlockState(pos).equals(after),"Redo did not restore placed state");require(count(p,Items.OAK_PLANKS)==initial,"Redo did not consume exactly one block");
  l.setBlock(pos,Blocks.DIRT.defaultBlockState(),3);Result c=undo(p);require(!c.success&&l.getBlockState(pos).is(Blocks.DIRT),"Conflict guard overwrote a changed block");l.setBlock(pos,before,3);clear(p.getUUID());
  return Result.ok("BUILD_UNDO_SELFTEST_OK: undo, redo, item accounting and conflict guard");
 }
 private static int count(ServerPlayer p,net.minecraft.world.item.Item item){int n=0;for(int i=0;i<36;i++){ItemStack s=p.getInventory().getItem(i);if(s.is(item))n+=s.getCount();}return n;}
 private static void require(boolean ok,String msg){if(!ok)throw new IllegalStateException(msg);}
 public static final class PlacementAction{
  final net.minecraft.resources.ResourceKey<Level> dimension;final BlockPos pos;final BlockState before,after;final ItemStack item;final boolean creative;
  public PlacementAction(net.minecraft.resources.ResourceKey<Level>d,BlockPos p,BlockState b,BlockState a,ItemStack i,boolean c){dimension=d;pos=p.immutable();before=b;after=a;item=i.copy();item.setCount(1);creative=c;}
 }
 public static final class Result{public final boolean success;public final String message;private Result(boolean s,String m){success=s;message=m;}public static Result ok(String m){return new Result(true,m);}public static Result fail(String m){return new Result(false,m);}}
 private static final class History{final Deque<PlacementAction>undo=new ArrayDeque<>(),redo=new ArrayDeque<>();}
}
