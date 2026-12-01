package com.minemods.buildundo.history;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class UndoManager {
    public static final int MAX_HISTORY = 50;
    private static final double MAX_DISTANCE_SQUARED = 64.0 * 64.0;
    private static final Map<UUID, PlayerHistory> HISTORIES = new HashMap<>();

    private UndoManager() {
    }

    public static void record(ServerPlayer player, PlacementAction action) {
        PlayerHistory history = HISTORIES.computeIfAbsent(player.getUUID(), ignored -> new PlayerHistory());
        history.undo.addLast(action);
        while (history.undo.size() > MAX_HISTORY) {
            history.undo.removeFirst();
        }
        history.redo.clear();
    }

    public static Result undo(ServerPlayer player) {
        return transfer(player, true);
    }

    public static Result redo(ServerPlayer player) {
        return transfer(player, false);
    }

    public static int undoCount(ServerPlayer player) {
        PlayerHistory history = HISTORIES.get(player.getUUID());
        return history == null ? 0 : history.undo.size();
    }

    public static int redoCount(ServerPlayer player) {
        PlayerHistory history = HISTORIES.get(player.getUUID());
        return history == null ? 0 : history.redo.size();
    }

    public static void clear(UUID playerId) {
        HISTORIES.remove(playerId);
    }

    private static Result transfer(ServerPlayer player, boolean undo) {
        PlayerHistory history = HISTORIES.get(player.getUUID());
        if (history == null) {
            return Result.failure(undo ? "Nothing to undo." : "Nothing to redo.");
        }

        Deque<PlacementAction> source = undo ? history.undo : history.redo;
        Deque<PlacementAction> destination = undo ? history.redo : history.undo;
        PlacementAction action = source.peekLast();
        if (action == null) {
            return Result.failure(undo ? "Nothing to undo." : "Nothing to redo.");
        }

        ServerLevel level = player.serverLevel();
        if (!level.dimension().equals(action.dimension())) {
            return Result.failure("Move back to the original dimension first.");
        }

        for (PlacementChange change : action.changes()) {
            BlockPos pos = change.pos();
            if (!level.hasChunkAt(pos)) {
                return Result.failure("The affected chunk is not loaded.");
            }
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > MAX_DISTANCE_SQUARED) {
                return Result.failure("Move within 64 blocks of the placement first.");
            }
            if (level.getBlockEntity(pos) != null) {
                return Result.failure("This placement now contains a block entity and cannot be changed safely.");
            }

            BlockState expected = undo ? change.after() : change.before();
            if (!level.getBlockState(pos).equals(expected)) {
                return Result.failure("The block has changed since that placement; history was kept unchanged.");
            }
        }

        boolean itemConsumed = false;
        if (!undo && !action.creativePlacement()) {
            if (!consumeOne(player, action.item())) {
                return Result.failure("You need the original block item in your inventory to redo this placement.");
            }
            itemConsumed = true;
        }

        List<PlacementChange> ordered = new ArrayList<>(action.changes());
        if (undo) {
            Collections.reverse(ordered);
        }

        List<PlacementChange> applied = new ArrayList<>();
        for (PlacementChange change : ordered) {
            BlockState target = undo ? change.before() : change.after();
            if (!level.setBlock(change.pos(), target, 3)) {
                rollback(level, applied, undo);
                if (itemConsumed) {
                    giveItem(player, action.item());
                }
                return Result.failure("Minecraft refused the block update; no history entry was consumed.");
            }
            applied.add(change);
        }

        if (undo && !action.creativePlacement()) {
            giveItem(player, action.item());
        }

        source.removeLast();
        destination.addLast(action);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();

        return Result.success(undo ? "Undid the last block placement." : "Redid the last block placement.");
    }

    private static void rollback(ServerLevel level, List<PlacementChange> applied, boolean wasUndo) {
        for (int i = applied.size() - 1; i >= 0; i--) {
            PlacementChange change = applied.get(i);
            BlockState rollbackState = wasUndo ? change.after() : change.before();
            level.setBlock(change.pos(), rollbackState, 3);
        }
    }

    private static boolean consumeOne(ServerPlayer player, ItemStack required) {
        for (int slot = 0; slot < 36; slot++) {
            ItemStack current = player.getInventory().getItem(slot);
            if (!current.isEmpty() && ItemStack.isSameItemSameComponents(current, required)) {
                current.shrink(1);
                player.getInventory().setItem(slot, current);
                player.getInventory().setChanged();
                return true;
            }
        }
        return false;
    }

    private static void giveItem(ServerPlayer player, ItemStack item) {
        ItemStack remainder = item.copy();
        remainder.setCount(1);
        if (!player.getInventory().add(remainder) && !remainder.isEmpty()) {
            player.drop(remainder, false);
        }
        player.getInventory().setChanged();
    }

    public record Result(boolean success, String message) {
        public static Result success(String message) {
            return new Result(true, message);
        }

        public static Result failure(String message) {
            return new Result(false, message);
        }
    }

    private static final class PlayerHistory {
        private final Deque<PlacementAction> undo = new ArrayDeque<>();
        private final Deque<PlacementAction> redo = new ArrayDeque<>();
    }
}
