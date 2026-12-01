package com.minemods.buildundo.fabric;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.minemods.buildundo.history.UndoManager;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class FabricHooks {
    private static final List<Pending> PENDING = new ArrayList<>();
    private FabricHooks() {}

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (level.isClientSide() || !(player instanceof ServerPlayer) || !(level instanceof ServerLevel)) {
                return InteractionResult.PASS;
            }
            ItemStack held = player.getItemInHand(hand);
            if (!(held.getItem() instanceof BlockItem)) return InteractionResult.PASS;
            BlockPos clicked = hit.getBlockPos();
            BlockPos target = level.getBlockState(clicked).canBeReplaced()
                    ? clicked : clicked.relative(hit.getDirection());
            PENDING.add(new Pending((ServerPlayer) player, (ServerLevel) level, target,
                    level.getBlockState(target), held.copy(), player.getAbilities().instabuild));
            return InteractionResult.PASS;
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> process());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            PENDING.clear();
            UndoManager.clearAll();
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) ->
                dispatcher.register(Commands.literal("buildundo")
                        .then(Commands.literal("undo").executes(c -> run(c.getSource(), true)))
                        .then(Commands.literal("redo").executes(c -> run(c.getSource(), false)))
                        .then(Commands.literal("status").executes(c -> {
                            c.getSource().getPlayerOrException();
                            c.getSource().sendSuccess(
                                    () -> Component.literal("Build Undo history is session-only."), false);
                            return 1;
                        }))
                        .then(Commands.literal("selftest")
                                .requires(source -> source.getEntity() == null)
                                .executes(c -> test(c.getSource())))));
    }

    private static void process() {
        for (Pending pending : PENDING) {
            BlockState after = pending.level.getBlockState(pending.pos);
            if (after.equals(pending.before) || after.isAir() || pending.level.getBlockEntity(pending.pos) != null
                    || !(pending.item.getItem() instanceof BlockItem)
                    || ((BlockItem) pending.item.getItem()).getBlock() != after.getBlock()) continue;
            ItemStack used = pending.item.copy();
            used.setCount(1);
            UndoManager.record(pending.player, new UndoManager.PlacementAction(
                    pending.level.dimension(), pending.pos, pending.before, after, used, pending.creative));
        }
        PENDING.clear();
    }

    private static int run(CommandSourceStack source, boolean undo) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        UndoManager.Result result = undo ? UndoManager.undo(player) : UndoManager.redo(player);
        if (result.success) source.sendSuccess(() -> Component.literal(result.message), false);
        else source.sendFailure(Component.literal(result.message));
        return result.success ? 1 : 0;
    }

    private static int test(CommandSourceStack source) {
        try {
            FakePlayer fake = FakePlayer.get(source.getLevel(),
                    new GameProfile(UUID.nameUUIDFromBytes("buildundo-selftest".getBytes(StandardCharsets.UTF_8)),
                            "BuildUndoTest"));
            fake.setPos(128.5, 250.0, 128.5);
            UndoManager.Result result = UndoManager.selfTest(fake);
            if (result.success) source.sendSuccess(() -> Component.literal(result.message), false);
            else source.sendFailure(Component.literal(result.message));
            return result.success ? 1 : 0;
        } catch (RuntimeException exception) {
            source.sendFailure(Component.literal("BUILD_UNDO_SELFTEST_FAILED: " + exception.getMessage()));
            return 0;
        }
    }

    private static final class Pending {
        final ServerPlayer player;
        final ServerLevel level;
        final BlockPos pos;
        final BlockState before;
        final ItemStack item;
        final boolean creative;
        Pending(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState before,
                ItemStack item, boolean creative) {
            this.player = player;
            this.level = level;
            this.pos = pos;
            this.before = before;
            this.item = item;
            this.creative = creative;
        }
    }
}
