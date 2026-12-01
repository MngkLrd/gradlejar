package com.minemods.buildundo.event;

import com.minemods.buildundo.BuildUndo;
import com.minemods.buildundo.history.UndoManager;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.EnumHand;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BuildUndo.MOD_ID)
public final class UndoEvents {
    private UndoEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || event instanceof BlockEvent.EntityMultiPlaceEvent
                || !(event.getEntity() instanceof ServerPlayerEntity)) return;
        ServerPlayerEntity player = (ServerPlayerEntity) event.getEntity();
        if (!(event.getWorld() instanceof WorldServer)) return;

        BlockSnapshot snapshot = event.getBlockSnapshot();
        BlockState before = snapshot.getReplacedBlock();
        BlockState after = event.getPlacedBlock();
        if (before.equals(after) || before.getBlock().hasTileEntity(before)
                || after.getBlock().hasTileEntity(after) || after.getBlock().isAir(after, event.getWorld(), snapshot.getPos())
                || after.getBlock().asItem() == Items.AIR) return;

        ItemStack used = ItemStack.EMPTY;
        for (EnumHand hand : EnumHand.values()) {
            ItemStack stack = player.getHeldItem(hand);
            if (!stack.isEmpty() && stack.getItem() instanceof ItemBlock
                    && ((ItemBlock) stack.getItem()).getBlock() == after.getBlock()) {
                used = stack.copy();
                break;
            }
        }
        if (used.isEmpty()) return;
        used.setCount(1);
        UndoManager.record(player, new UndoManager.PlacementAction(player.dimension, snapshot.getPos(),
                before, after, used, player.abilities.isCreativeMode));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getPlayer() != null) UndoManager.clear(event.getPlayer().getUniqueID());
    }
}
