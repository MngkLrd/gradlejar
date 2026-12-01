package com.minemods.buildundo.event;

import com.minemods.buildundo.BuildUndo;import com.minemods.buildundo.command.BuildUndoCommand;import com.minemods.buildundo.history.UndoManager;
import net.minecraft.block.BlockState;import net.minecraft.entity.player.ServerPlayerEntity;import net.minecraft.item.BlockItem;import net.minecraft.item.ItemStack;import net.minecraft.item.Items;import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.BlockSnapshot;import net.minecraftforge.event.world.BlockEvent;import net.minecraftforge.event.entity.player.PlayerEvent;import net.minecraftforge.eventbus.api.EventPriority;import net.minecraftforge.eventbus.api.SubscribeEvent;import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid=BuildUndo.MOD_ID)
public final class UndoEvents{
 @SubscribeEvent(priority=EventPriority.LOWEST)public static void onPlaced(BlockEvent.EntityPlaceEvent e){if(e.isCanceled()||e instanceof BlockEvent.EntityMultiPlaceEvent||!(e.getEntity() instanceof ServerPlayerEntity))return;ServerPlayerEntity p=(ServerPlayerEntity)e.getEntity();if(!(e.getWorld() instanceof ServerWorld))return;ServerWorld w=(ServerWorld)e.getWorld();BlockSnapshot s=e.getBlockSnapshot();BlockState before=s.getReplacedBlock(),after=e.getPlacedBlock();if(before.equals(after)||before.getBlock().hasTileEntity(before)||after.getBlock().hasTileEntity(after)||after.getBlock().asItem()==Items.AIR)return;ItemStack used=find(p,after);if(used.isEmpty())return;used.setCount(1);UndoManager.record(p,new UndoManager.PlacementAction(p.dimension,s.getPos(),before,after,used,p.abilities.isCreativeMode));}
 @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getPlayer() instanceof ServerPlayerEntity)UndoManager.clear(e.getPlayer().getUniqueID());}
 private static ItemStack find(ServerPlayerEntity p,BlockState state){for(net.minecraft.util.Hand h:net.minecraft.util.Hand.values()){ItemStack s=p.getHeldItem(h);if(!s.isEmpty()&&s.getItem() instanceof BlockItem&&((BlockItem)s.getItem()).getBlock()==state.getBlock())return s.copy();}return ItemStack.EMPTY;}
}
