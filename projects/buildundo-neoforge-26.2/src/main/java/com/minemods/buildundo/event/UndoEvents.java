package com.minemods.buildundo.event;

import com.minemods.buildundo.BuildUndo;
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
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = BuildUndo.MOD_ID)
public final class UndoEvents {
    private UndoEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || event instanceof BlockEvent.EntityMultiPlaceEvent
                || !(event.getEntity() instanceof ServerPlayer)) return;
        ServerPlayer player = (ServerPlayer) event.getEntity();
        if (!(event.getLevel() instanceof ServerLevel)) return;
        ServerLevel level = (ServerLevel) event.getLevel();

        BlockSnapshot snapshot = event.getBlockSnapshot();
        BlockState before = snapshot.getState();
        BlockState after = snapshot.getCurrentState();
        if (before.equals(after) || before.hasBlockEntity() || after.hasBlockEntity()
                || after.isAir() || after.getBlock().asItem() == Items.AIR) return;

        ItemStack used = findUsedBlockItem(player, after);
        if (used.isEmpty()) return;
        used.setCount(1);
        UndoManager.record(player, new UndoManager.PlacementAction(
                level.dimension(), snapshot.getPos(), before, after, used, player.getAbilities().instabuild));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            UndoManager.clear(event.getEntity().getUUID());
        }
    }

    private static ItemStack findUsedBlockItem(ServerPlayer player, BlockState placedState) {
        ItemStack match = ItemStack.EMPTY;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem
                    && ((BlockItem) stack.getItem()).getBlock() == placedState.getBlock()) {
                if (!match.isEmpty() && !ItemStack.isSameItemSameComponents(match, stack)) return ItemStack.EMPTY;
                match = stack.copy();
            }
        }
        return match;
    }
}
