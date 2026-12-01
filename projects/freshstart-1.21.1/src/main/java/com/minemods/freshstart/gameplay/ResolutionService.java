package com.minemods.freshstart.gameplay;

import com.minemods.freshstart.registry.ModItems;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class ResolutionService {
    private static final String DATA_KEY = "freshstart_resolution";

    private ResolutionService() {
    }

    private static CompoundTag data(Player player) {
        CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(DATA_KEY, Tag.TAG_COMPOUND)) {
            persistent.put(DATA_KEY, new CompoundTag());
        }
        return persistent.getCompound(DATA_KEY);
    }

    public static ResolutionGoal activeGoal(Player player) {
        return ResolutionGoal.byId(data(player).getString("goal"));
    }

    public static boolean hasActive(Player player) {
        return activeGoal(player) != null;
    }

    public static int progress(Player player) {
        return data(player).getInt("progress");
    }

    public static boolean isActive(Player player, ResolutionGoal goal) {
        return activeGoal(player) == goal;
    }

    public static boolean start(ServerPlayer player, ResolutionGoal goal) {
        CompoundTag state = data(player);
        if (activeGoal(player) != null) {
            return false;
        }
        state.putString("goal", goal.id());
        state.putInt("progress", 0);
        state.put("visited", new ListTag());
        player.sendSystemMessage(Component.translatable(
                "message.freshstart.started", goal.displayName(), goal.target()));
        return true;
    }

    public static void activateOrReport(ServerPlayer player) {
        ResolutionGoal active = activeGoal(player);
        if (active == null) {
            ResolutionGoal[] goals = ResolutionGoal.values();
            start(player, goals[player.getRandom().nextInt(goals.length)]);
            return;
        }
        player.sendSystemMessage(Component.translatable(
                "message.freshstart.progress", active.displayName(), progress(player), active.target()));
    }

    public static void abandon(ServerPlayer player) {
        CompoundTag state = data(player);
        if (activeGoal(player) == null) {
            player.sendSystemMessage(Component.translatable("message.freshstart.no_active"));
            return;
        }
        state.remove("goal");
        state.remove("progress");
        state.remove("visited");
        player.sendSystemMessage(Component.translatable("message.freshstart.abandoned"));
    }

    public static boolean recordOreMined(ServerPlayer player) {
        return record(player, ResolutionGoal.MINER, 1);
    }

    public static boolean recordBlockPlaced(ServerPlayer player) {
        return record(player, ResolutionGoal.BUILDER, 1);
    }

    public static boolean recordHostileKilled(ServerPlayer player) {
        return record(player, ResolutionGoal.GUARDIAN, 1);
    }

    public static boolean visitBiome(ServerPlayer player, String biomeId) {
        if (!isActive(player, ResolutionGoal.EXPLORER)) {
            return false;
        }
        CompoundTag state = data(player);
        ListTag visited = state.getList("visited", Tag.TAG_STRING);
        for (int i = 0; i < visited.size(); i++) {
            if (visited.getString(i).equals(biomeId)) {
                return false;
            }
        }
        visited.add(StringTag.valueOf(biomeId));
        state.put("visited", visited);
        return record(player, ResolutionGoal.EXPLORER, 1);
    }

    private static boolean record(ServerPlayer player, ResolutionGoal goal, int amount) {
        if (amount <= 0 || !isActive(player, goal)) {
            return false;
        }
        CompoundTag state = data(player);
        int before = state.getInt("progress");
        int after = Math.min(goal.target(), before + amount);
        state.putInt("progress", after);

        if (after >= goal.target()) {
            complete(player, goal, state);
            return true;
        }

        if ((after * 4) / goal.target() > (before * 4) / goal.target()) {
            player.displayClientMessage(Component.translatable(
                    "message.freshstart.progress", goal.displayName(), after, goal.target()), true);
        }
        return false;
    }

    private static void complete(ServerPlayer player, ResolutionGoal goal, CompoundTag state) {
        state.remove("goal");
        state.remove("progress");
        state.remove("visited");
        state.putInt("completed", state.getInt("completed") + 1);

        ItemStack reward = new ItemStack(ModItems.WISH_STAR.get());
        if (!player.getInventory().add(reward)) {
            player.drop(reward, false);
        }

        ServerLevel level = player.serverLevel();
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.8F, 1.25F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                player.getX(), player.getY() + 1.0D, player.getZ(),
                18, 0.45D, 0.55D, 0.45D, 0.02D);
        player.sendSystemMessage(Component.translatable(
                "message.freshstart.completed", goal.displayName()));
    }

    public static void copyData(Player original, Player replacement) {
        CompoundTag originalData = original.getPersistentData();
        if (originalData.contains(DATA_KEY, Tag.TAG_COMPOUND)) {
            replacement.getPersistentData().put(DATA_KEY, originalData.getCompound(DATA_KEY).copy());
        }
    }

    public static void clear(Player player) {
        player.getPersistentData().remove(DATA_KEY);
    }

    public static int completedCount(Player player) {
        return data(player).getInt("completed");
    }
}
