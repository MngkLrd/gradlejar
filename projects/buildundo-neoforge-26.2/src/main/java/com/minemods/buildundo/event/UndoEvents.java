package com.minemods.buildundo.event;
import com.minemods.buildundo.BuildUndo;
import com.minemods.buildundo.command.UndoCommands;
import com.minemods.buildundo.history.UndoManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
@EventBusSubscriber(modid=BuildUndo.MOD_ID)
public final class UndoEvents{
 private UndoEvents(){}
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void place(BlockEvent.EntityPlaceEvent e){if(e.isCanceled()||e instanceof BlockEvent.EntityMultiPlaceEvent||!(e.getEntity() instanceof ServerPlayer))return;ServerPlayer p=(ServerPlayer)e.getEntity();if(!(event.getLevel() instanceof ServerLevel))return;ServerLevel l=(ServerLevel)event.getLevel();BlockSnapshot s=e.getBlockSnapshot();BlockState before=snapshot.getState(),after=snapshot.getCurrentState();if(before.equals(after)||before.hasBlockEntity()||after.hasBlockEntity()||after.isAir()||after.getBlock().asItem()==Items.AIR)return;ItemStack used=find(p,after);if(used.isEmpty())return;used.setCount(1);UndoManager.record(p,new UndoManager.PlacementAction(l.dimension(),s.getPos(),before,after,used,p.getAbilities().instabuild));}
 @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer)UndoManager.clear(e.getEntity().getUUID());}
 @SubscribeEvent public static void commands(RegisterCommandsEvent e){UndoCommands.register(e);}
 private static ItemStack find(ServerPlayer p,BlockState state){ItemStack match=ItemStack.EMPTY;for(InteractionHand h:InteractionHand.values()){ItemStack s=p.getItemInHand(h);if(!s.isEmpty()&&s.getItem() instanceof BlockItem&&((BlockItem)s.getItem()).getBlock()==state.getBlock()){if(!match.isEmpty()&&!ItemStack.isSameItemSameComponents(match,stack))return ItemStack.EMPTY;match=s.copy();}}return match;}
}
