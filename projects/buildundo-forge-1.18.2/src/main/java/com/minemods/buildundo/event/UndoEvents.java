package com.minemods.buildundo.event;

import com.minemods.buildundo.BuildUndo;
import com.minemods.buildundo.history.UndoManager;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;

@Mod.EventBusSubscriber(modid = BuildUndo.MOD_ID)
public final class UndoEvents {
    private UndoEvents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || event instanceof BlockEvent.EntityMultiPlaceEvent
                || !(event.getEntity() instanceof ServerPlayer)) return;
        ServerPlayer player = (ServerPlayer) event.getEntity();
        if (!(event.getWorld() instanceof ServerLevel)) return;
        ServerLevel level = (ServerLevel) event.getWorld();

        BlockSnapshot snapshot = event.getBlockSnapshot();
        BlockState before = snapshot.getReplacedBlock();
        BlockState after = event.getPlacedBlock();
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
                if (!match.isEmpty() && !ItemStack.isSameItemSameTags(match, stack)) return ItemStack.EMPTY;
                match = stack.copy();
            }
        }
        return match;
    }
}
