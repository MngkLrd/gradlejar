package com.minemods.buildundo.event;

import java.util.List;
import com.minemods.buildundo.BuildUndo;
import com.minemods.buildundo.command.UndoCommands;
import com.minemods.buildundo.history.PlacementAction;
import com.minemods.buildundo.history.PlacementChange;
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

@EventBusSubscriber(modid = BuildUndo.MOD_ID)
public final class UndoEvents {
    private UndoEvents() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || event instanceof BlockEvent.EntityMultiPlaceEvent) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        BlockSnapshot snapshot = event.getBlockSnapshot();
        BlockState before = snapshot.getState();
        BlockState after = snapshot.getCurrentState();

        if (before.equals(after) || before.hasBlockEntity() || after.hasBlockEntity() || after.isAir()) {
            return;
        }
        if (after.getBlock().asItem() == Items.AIR) {
            return;
        }

        ItemStack usedItem = findUsedBlockItem(player, after);
        if (usedItem.isEmpty()) {
            return;
        }
        usedItem.setCount(1);

        PlacementChange change = new PlacementChange(snapshot.getPos(), before, after);
        PlacementAction action = new PlacementAction(
                level.dimension(),
                List.of(change),
                usedItem,
                player.getAbilities().instabuild
        );
        UndoManager.record(player, action);
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UndoManager.clear(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        UndoCommands.register(event);
    }

    private static ItemStack findUsedBlockItem(ServerPlayer player, BlockState placedState) {
        ItemStack match = ItemStack.EMPTY;
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (!stack.isEmpty() && stack.getItem() instanceof BlockItem blockItem
                    && blockItem.getBlock() == placedState.getBlock()) {
                if (!match.isEmpty() && !ItemStack.isSameItemSameComponents(match, stack)) {
                    return ItemStack.EMPTY;
                }
                match = stack.copy();
            }
        }
        return match;
    }
}
