package com.minemods.freshstart.gameplay;

import com.mojang.authlib.GameProfile;
import com.minemods.freshstart.event.ResolutionEvents;
import com.minemods.freshstart.item.ResolutionBookItem;
import com.minemods.freshstart.item.WishStarItem;
import com.minemods.freshstart.registry.ModCreativeTabs;
import com.minemods.freshstart.registry.ModItems;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

public final class ResolutionSelfTest {
    private ResolutionSelfTest() {
    }

    public static void runBook(MinecraftServer server) {
        FakePlayer player = fake(server.overworld(), "FreshStartBookTest");
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.RESOLUTION_BOOK.get()));
            ((ResolutionBookItem) ModItems.RESOLUTION_BOOK.get()).use(
                    player.level(), player, InteractionHand.MAIN_HAND);

            require(ResolutionService.hasActive(player), "Using the journal did not start a resolution");
            ResolutionGoal first = ResolutionService.activeGoal(player);
            int initialProgress = ResolutionService.progress(player);

            ((ResolutionBookItem) ModItems.RESOLUTION_BOOK.get()).use(
                    player.level(), player, InteractionHand.MAIN_HAND);
            require(ResolutionService.activeGoal(player) == first, "Using the journal replaced an active resolution");
            require(ResolutionService.progress(player) == initialProgress, "Checking the journal changed progress");

            ResolutionService.abandon(player);
            require(!ResolutionService.hasActive(player), "Abandon did not clear the active resolution");
        } finally {
            clean(player);
        }
    }

    public static void runProgress(MinecraftServer server) {
        FakePlayer player = fake(server.overworld(), "FreshStartProgressTest");
        try {
            require(ResolutionService.start(player, ResolutionGoal.EXPLORER), "Could not start explorer goal");
            ResolutionService.visitBiome(player, "minecraft:plains");
            ResolutionService.visitBiome(player, "minecraft:plains");
            require(ResolutionService.progress(player) == 1, "Repeated biome visit counted twice");

            ResolutionService.visitBiome(player, "minecraft:forest");
            ResolutionService.visitBiome(player, "minecraft:taiga");
            ResolutionService.visitBiome(player, "minecraft:desert");
            require(ResolutionService.progress(player) == 4, "Unique biome progress is incorrect");
            require(ResolutionService.activeGoal(player) == ResolutionGoal.EXPLORER, "Explorer goal completed too early");
            ResolutionService.abandon(player);

            require(ResolutionService.start(player, ResolutionGoal.MINER), "Could not start miner goal");
            ResolutionService.recordOreMined(player);
            require(ResolutionService.progress(player) == 1, "Ore progress was not recorded");
            require(ResolutionEvents.isOre(Blocks.IRON_ORE.defaultBlockState()), "Iron ore tag predicate failed");
            require(!ResolutionEvents.isOre(Blocks.STONE.defaultBlockState()), "Stone was incorrectly counted as ore");
            ResolutionService.abandon(player);

            require(ResolutionService.start(player, ResolutionGoal.BUILDER), "Could not start builder goal");
            ResolutionService.recordBlockPlaced(player);
            require(ResolutionService.progress(player) == 1, "Block placement progress was not recorded");
            ResolutionService.abandon(player);

            require(ResolutionService.start(player, ResolutionGoal.GUARDIAN), "Could not start guardian goal");
            ResolutionService.recordHostileKilled(player);
            require(ResolutionService.progress(player) == 1, "Hostile kill progress was not recorded");

            GameProfile cloneProfile = new GameProfile(UUID.nameUUIDFromBytes(
                    "FreshStartCloneTest".getBytes(StandardCharsets.UTF_8)), "FreshStartCloneTest");
            FakePlayer clone = FakePlayerFactory.get(server.overworld(), cloneProfile);
            clean(clone);
            ResolutionService.copyData(player, clone);
            require(ResolutionService.activeGoal(clone) == ResolutionGoal.GUARDIAN,
                    "Resolution did not survive player cloning");
            require(ResolutionService.progress(clone) == 1, "Progress did not survive player cloning");
            clean(clone);
        } finally {
            clean(player);
        }
    }

    public static void runReward(MinecraftServer server) {
        FakePlayer player = fake(server.overworld(), "FreshStartRewardTest");
        try {
            require(ResolutionService.start(player, ResolutionGoal.BUILDER), "Could not start reward test goal");
            for (int i = 0; i < ResolutionGoal.BUILDER.target() - 1; i++) {
                ResolutionService.recordBlockPlaced(player);
            }
            require(ResolutionService.progress(player) == ResolutionGoal.BUILDER.target() - 1,
                    "Progress before completion is incorrect");
            ResolutionService.recordBlockPlaced(player);

            require(!ResolutionService.hasActive(player), "Completed goal remained active");
            require(ResolutionService.completedCount(player) == 1, "Completion counter was not incremented");

            ItemStack reward = takeWishStar(player.getInventory());
            require(!reward.isEmpty(), "Completing a resolution did not grant a Star of Hope");
            player.setItemInHand(InteractionHand.MAIN_HAND, reward);
            ((WishStarItem) ModItems.WISH_STAR.get()).use(player.level(), player, InteractionHand.MAIN_HAND);

            require(player.hasEffect(MobEffects.LUCK), "Star did not grant Luck");
            require(player.hasEffect(MobEffects.ABSORPTION), "Star did not grant Absorption");
            require(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "Star was not consumed");
        } finally {
            clean(player);
        }
    }

    public static void runCreativeTab(MinecraftServer server) {
        CreativeModeTab tab = ModCreativeTabs.MAIN.get();
        require(tab.getIconItem().is(ModItems.WISH_STAR.get()),
                "Creative tab icon is not the Star of Hope");

        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(
                FeatureFlags.DEFAULT_FLAGS, false, server.registryAccess()));

        int journalIndex = -1;
        int starIndex = -1;
        int index = 0;
        for (ItemStack entry : tab.getDisplayItems()) {
            if (entry.is(ModItems.RESOLUTION_BOOK.get())) {
                journalIndex = index;
            }
            if (entry.is(ModItems.WISH_STAR.get())) {
                starIndex = index;
            }
            index++;
        }

        require(journalIndex >= 0, "Creative tab is missing the Resolution Journal");
        require(starIndex >= 0, "Creative tab is missing the Star of Hope");
        require(journalIndex < starIndex, "Creative tab item order is incorrect");
        require(tab.hasAnyItems(), "Creative tab has no visible items");
    }

    private static FakePlayer fake(ServerLevel level, String name) {
        UUID id = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
        FakePlayer player = FakePlayerFactory.get(level, new GameProfile(id, name));
        clean(player);
        return player;
    }

    private static ItemStack takeWishStar(Inventory inventory) {
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(ModItems.WISH_STAR.get())) {
                ItemStack result = stack.copy();
                inventory.setItem(slot, ItemStack.EMPTY);
                return result;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void clean(FakePlayer player) {
        ResolutionService.clear(player);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }
}
