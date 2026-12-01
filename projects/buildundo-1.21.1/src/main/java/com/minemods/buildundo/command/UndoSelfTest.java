package com.minemods.buildundo.command;

import com.mojang.authlib.GameProfile;
import com.minemods.buildundo.history.UndoManager;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

public final class UndoSelfTest {
    private UndoSelfTest() {
    }

    public static void run(MinecraftServer server) {
        ServerLevel level = server.overworld();
        BlockPos target = new BlockPos(128, 300, 128);
        BlockPos support = target.below();
        level.getChunkAt(target);

        BlockSnapshot originalTarget = BlockSnapshot.create(level.dimension(), level, target, 3);
        BlockSnapshot originalSupport = BlockSnapshot.create(level.dimension(), level, support, 3);

        UUID testId = UUID.nameUUIDFromBytes("buildundo-selftest".getBytes(StandardCharsets.UTF_8));
        UUID otherId = UUID.nameUUIDFromBytes("buildundo-selftest-other".getBytes(StandardCharsets.UTF_8));
        FakePlayer fake = FakePlayerFactory.get(level, new GameProfile(testId, "BuildUndoTest"));
        FakePlayer other = FakePlayerFactory.get(level, new GameProfile(otherId, "BuildUndoOther"));

        UndoManager.clear(testId);
        UndoManager.clear(otherId);
        fake.getInventory().clearContent();
        fake.setGameMode(GameType.SURVIVAL);
        fake.setPos(target.getX() + 0.5, target.getY(), target.getZ() - 2.5);

        try {
            level.setBlock(support, Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(target, Blocks.AIR.defaultBlockState(), 3);

            ItemStack held = new ItemStack(Blocks.OAK_PLANKS);
            fake.setItemInHand(InteractionHand.MAIN_HAND, held);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(support), Direction.UP, support, false);
            InteractionResult placeResult = held.useOn(new BlockPlaceContext(fake, InteractionHand.MAIN_HAND, held, hit));

            require(placeResult.consumesAction(), "Fake player could not place the test block");
            require(level.getBlockState(target).is(Blocks.OAK_PLANKS), "The test block was not placed");
            require(UndoManager.undoCount(fake) == 1, "The placement event was not recorded");
            require(!UndoManager.undo(other).success(), "A different player accessed another player's history");

            UndoManager.Result undo = UndoManager.undo(fake);
            require(undo.success(), "Undo failed: " + undo.message());
            require(level.getBlockState(target).isAir(), "Undo did not restore the original air block");
            require(countItem(fake.getInventory(), Items.OAK_PLANKS) == 1, "Undo did not refund exactly one block");

            UndoManager.Result redo = UndoManager.redo(fake);
            require(redo.success(), "Redo failed: " + redo.message());
            require(level.getBlockState(target).is(Blocks.OAK_PLANKS), "Redo did not restore the placed block");
            require(countItem(fake.getInventory(), Items.OAK_PLANKS) == 0, "Redo did not consume the refunded block");

            level.setBlock(target, Blocks.DIRT.defaultBlockState(), 3);
            UndoManager.Result conflict = UndoManager.undo(fake);
            require(!conflict.success(), "Undo overwrote a block changed after the original placement");
            require(level.getBlockState(target).is(Blocks.DIRT), "Conflict protection changed the replacement block");
        } finally {
            UndoManager.clear(testId);
            UndoManager.clear(otherId);
            fake.getInventory().clearContent();
            originalTarget.restore(3);
            originalSupport.restore(3);
        }
    }

    private static int countItem(Inventory inventory, net.minecraft.world.item.Item item) {
        int count = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(item)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
