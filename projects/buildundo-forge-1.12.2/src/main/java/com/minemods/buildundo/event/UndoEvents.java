package com.minemods.buildundo.event;

import com.minemods.buildundo.BuildUndo;
import com.minemods.buildundo.history.UndoManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid=BuildUndo.MOD_ID)
public final class UndoEvents {
 @SubscribeEvent(priority=EventPriority.LOWEST)
 public static void onPlaced(BlockEvent.EntityPlaceEvent e){if(e.isCanceled()||e instanceof BlockEvent.EntityMultiPlaceEvent||!(e.getEntity() instanceof EntityPlayerMP))return;EntityPlayerMP p=(EntityPlayerMP)e.getEntity();if(!(e.getWorld() instanceof WorldServer))return;WorldServer w=(WorldServer)e.getWorld();BlockSnapshot snap=e.getBlockSnapshot();net.minecraft.block.state.IBlockState before=snap.getReplacedBlock(),after=e.getPlacedBlock();if(before.equals(after)||before.getBlock().hasTileEntity(before)||after.getBlock().hasTileEntity(after)||after.getBlock().isAir(after,w,snap.getPos()))return;ItemStack used=ItemStack.EMPTY;if(e instanceof BlockEvent.PlaceEvent)used=((BlockEvent.PlaceEvent)e).getItemInHand().copy();if(used.isEmpty()){for(net.minecraft.util.EnumHand h:net.minecraft.util.EnumHand.values()){ItemStack s=p.getHeldItem(h);if(!s.isEmpty()&&s.getItem() instanceof ItemBlock&&((ItemBlock)s.getItem()).getBlock()==after.getBlock()){used=s.copy();break;}}}if(used.isEmpty()||!(used.getItem() instanceof ItemBlock))return;used.setCount(1);UndoManager.record(p,new UndoManager.PlacementAction(p.dimension,snap.getPos(),before,after,used,p.capabilities.isCreativeMode));}
 @SubscribeEvent public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e){EntityPlayer p=e.player;if(p!=null)UndoManager.clear(p.getUniqueID());}
}
