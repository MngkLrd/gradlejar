package com.minemods.buildundo.history;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;

public final class UndoManager {
 public static final int MAX_HISTORY=50;
 private static final Map<UUID,History> HISTORIES=new HashMap<UUID,History>();
 private UndoManager(){}
 public static void record(EntityPlayerMP p,PlacementAction a){History h=HISTORIES.get(p.getUniqueID());if(h==null){h=new History();HISTORIES.put(p.getUniqueID(),h);}h.undo.addLast(a);while(h.undo.size()>MAX_HISTORY)h.undo.removeFirst();h.redo.clear();}
 public static Result undo(EntityPlayerMP p){return transfer(p,true);} public static Result redo(EntityPlayerMP p){return transfer(p,false);} public static void clear(UUID id){HISTORIES.remove(id);}
 private static Result transfer(EntityPlayerMP p,boolean undo){History h=HISTORIES.get(p.getUniqueID());if(h==null)return Result.fail("Nothing to "+(undo?"undo.":"redo."));Deque<PlacementAction> src=undo?h.undo:h.redo,dst=undo?h.redo:h.undo;PlacementAction a=src.peekLast();if(a==null)return Result.fail("Nothing to "+(undo?"undo.":"redo."));WorldServer w=p.getServerWorld();if(p.dimension!=a.dimension)return Result.fail("Return to the original dimension first.");BlockPos pos=a.pos;if(!w.isBlockLoaded(pos))return Result.fail("The affected chunk is not loaded.");if(p.getDistanceSq(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5)>4096)return Result.fail("Move within 64 blocks of the placement first.");if(w.getTileEntity(pos)!=null)return Result.fail("This position now contains a tile entity.");IBlockState expected=undo?a.after:a.before;if(!w.getBlockState(pos).equals(expected))return Result.fail("The block changed after placement; history was kept unchanged.");boolean consumed=false;if(!undo&&!a.creative){if(!consume(p,a.item))return Result.fail("You need the original block item to redo this placement.");consumed=true;}if(!w.setBlockState(pos,undo?a.before:a.after,3)){if(consumed)give(p,a.item);return Result.fail("Minecraft refused the block update.");}if(undo&&!a.creative)give(p,a.item);src.removeLast();dst.addLast(a);p.inventory.markDirty();p.openContainer.detectAndSendChanges();return Result.ok(undo?"Undid the last block placement.":"Redid the last block placement.");}
 private static boolean consume(EntityPlayerMP p,ItemStack req){for(int i=0;i<36;i++){ItemStack s=p.inventory.getStackInSlot(i);if(!s.isEmpty()&&ItemStack.areItemsEqual(s,req)&&ItemStack.areItemStackTagsEqual(s,req)){s.shrink(1);p.inventory.setInventorySlotContents(i,s);return true;}}return false;}
 private static void give(EntityPlayerMP p,ItemStack original){ItemStack s=original.copy();s.setCount(1);if(!p.inventory.addItemStackToInventory(s))p.dropItem(s,false);}
 public static Result selfTest(EntityPlayerMP p){WorldServer w=p.getServerWorld();BlockPos pos=p.getPosition().up(4);IBlockState before=w.getBlockState(pos),after=Blocks.PLANKS.getStateFromMeta(0);int initial=count(p,Items.OAK_PLANKS);clear(p.getUniqueID());w.setBlockState(pos,after,3);record(p,new PlacementAction(p.dimension,pos,before,after,new ItemStack(Items.OAK_PLANKS),false));Result u=undo(p);require(u.success&&w.getBlockState(pos).equals(before),"Undo did not restore original state");require(count(p,Items.OAK_PLANKS)==initial+1,"Undo did not refund one plank");Result r=redo(p);require(r.success&&w.getBlockState(pos).equals(after),"Redo did not restore placed state");require(count(p,Items.OAK_PLANKS)==initial,"Redo did not consume one plank");w.setBlockState(pos,Blocks.DIRT.getDefaultState(),3);Result c=undo(p);require(!c.success&&w.getBlockState(pos).getBlock()==Blocks.DIRT,"Conflict guard overwrote a changed block");w.setBlockState(pos,before,3);clear(p.getUniqueID());return Result.ok("BUILD_UNDO_SELFTEST_OK: undo, redo, item accounting and conflict guard");}
 private static int count(EntityPlayerMP p,Item item){int n=0;for(int i=0;i<36;i++){ItemStack s=p.inventory.getStackInSlot(i);if(!s.isEmpty()&&s.getItem()==item)n+=s.getCount();}return n;}
 private static void require(boolean ok,String msg){if(!ok)throw new IllegalStateException(msg);}
 public static final class PlacementAction{final int dimension;final BlockPos pos;final IBlockState before,after;final ItemStack item;final boolean creative;public PlacementAction(int d,BlockPos p,IBlockState b,IBlockState a,ItemStack i,boolean c){dimension=d;pos=p;before=b;after=a;item=i.copy();item.setCount(1);creative=c;}}
 public static final class Result{public final boolean success;public final String message;private Result(boolean s,String m){success=s;message=m;}public static Result ok(String m){return new Result(true,m);}public static Result fail(String m){return new Result(false,m);}}
 private static final class History{final Deque<PlacementAction>undo=new ArrayDeque<PlacementAction>(),redo=new ArrayDeque<PlacementAction>();}
}
