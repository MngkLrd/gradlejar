package com.minemods.buildundo.fabric;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.minemods.buildundo.history.UndoManager;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.BlockState;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

public final class FabricHooks {
    private static final List<Pending> PENDING = new ArrayList<>();
    private FabricHooks() {}

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (world.isClient || !(player instanceof ServerPlayerEntity) || !(world instanceof ServerWorld)) {
                return ActionResult.PASS;
            }
            ItemStack held = player.getStackInHand(hand);
            if (!(held.getItem() instanceof BlockItem)) return ActionResult.PASS;
            BlockPos clicked = hit.getBlockPos();
            BlockPos target = world.getBlockState(clicked).isAir() ? clicked : clicked.offset(hit.getSide());
            BlockState before = world.getBlockState(target);
            PENDING.add(new Pending((ServerPlayerEntity) player, (ServerWorld) world, target, before,
                    held.copy(), player.getAbilities().creativeMode));
            return ActionResult.PASS;
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> process());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            PENDING.clear();
            UndoManager.clearAll();
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                UndoManager.clear(handler.player.getUuid()));
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
    }

    private static void process() {
        for (Pending pending : PENDING) {
            BlockState after = pending.world.getBlockState(pending.pos);
            if (after.equals(pending.before) || after.isAir() || pending.world.getBlockEntity(pending.pos) != null
                    || !(pending.item.getItem() instanceof BlockItem)
                    || ((BlockItem) pending.item.getItem()).getBlock() != after.getBlock()) continue;
            ItemStack used = pending.item.copy();
            used.setCount(1);
            UndoManager.record(pending.player, new UndoManager.PlacementAction(
                    pending.world.getRegistryKey().getValue().toString(), pending.pos,
                    pending.before, after, used, pending.creative));
        }
        PENDING.clear();
    }

    private static void registerCommands(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("buildundo")
                .then(CommandManager.literal("undo").executes(context -> run(context.getSource(), true)))
                .then(CommandManager.literal("redo").executes(context -> run(context.getSource(), false)))
                .then(CommandManager.literal("status").executes(context -> status(context.getSource())))
                .then(CommandManager.literal("selftest")
                        .requires(source -> source.hasPermissionLevel(2))
                        .executes(context -> test(context.getSource()))));
    }

    private static int run(ServerCommandSource source, boolean undo) throws CommandSyntaxException {
        ServerPlayerEntity player = source.getPlayer();
        UndoManager.Result result = undo ? UndoManager.undo(player) : UndoManager.redo(player);
        if (result.success) source.sendFeedback(() -> Text.literal(result.message), false);
        else source.sendError(Text.of(result.message));
        return result.success ? 1 : 0;
    }

    private static int status(ServerCommandSource source) throws CommandSyntaxException {
        source.getPlayer();
        source.sendFeedback(() -> Text.literal("Build Undo history is session-only."), false);
        return 1;
    }

    private static int test(ServerCommandSource source) {
        try {
            FakePlayer fake = FakePlayer.get(source.getWorld(),
                    new GameProfile(UUID.nameUUIDFromBytes("buildundo-selftest".getBytes(StandardCharsets.UTF_8)),
                            "BuildUndoTest"));
            fake.setPosition(128.5, 250.0, 128.5);
            UndoManager.Result result = UndoManager.selfTest(fake);
            if (result.success) source.sendFeedback(() -> Text.literal(result.message), false);
            else source.sendError(Text.of(result.message));
            return result.success ? 1 : 0;
        } catch (RuntimeException exception) {
            source.sendError(Text.of("BUILD_UNDO_SELFTEST_FAILED: " + exception.getMessage()));
            return 0;
        }
    }

    private static final class Pending {
        final ServerPlayerEntity player;
        final ServerWorld world;
        final BlockPos pos;
        final BlockState before;
        final ItemStack item;
        final boolean creative;
        Pending(ServerPlayerEntity player, ServerWorld world, BlockPos pos, BlockState before,
                ItemStack item, boolean creative) {
            this.player = player;
            this.world = world;
            this.pos = pos;
            this.before = before;
            this.item = item;
            this.creative = creative;
        }
    }
}
