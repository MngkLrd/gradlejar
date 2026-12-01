package com.minemods.freshstart.event;

import com.minemods.freshstart.gameplay.ResolutionGoal;
import com.minemods.freshstart.gameplay.ResolutionService;
import com.minemods.freshstart.gameplay.ResolutionSelfTest;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class ResolutionCommands {
    private ResolutionCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("freshstart")
                        .then(Commands.literal("status").executes(context -> showStatus(context.getSource())))
                        .then(Commands.literal("selftest")
                                .requires(source -> source.hasPermission(2))
                                .then(Commands.literal("book").executes(context -> run(context.getSource(), "book")))
                                .then(Commands.literal("progress").executes(context -> run(context.getSource(), "progress")))
                                .then(Commands.literal("reward").executes(context -> run(context.getSource(), "reward")))
                                .then(Commands.literal("creative_tab").executes(context -> run(context.getSource(), "creative_tab")))
                                .then(Commands.literal("all").executes(context -> run(context.getSource(), "all"))))
        );
    }

    private static int showStatus(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ResolutionGoal goal = ResolutionService.activeGoal(player);
        if (goal == null) {
            source.sendSuccess(() -> Component.translatable("message.freshstart.no_active"), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(
                "message.freshstart.progress", goal.displayName(), ResolutionService.progress(player), goal.target()), false);
        return 1;
    }

    private static int run(CommandSourceStack source, String test) {
        try {
            switch (test) {
                case "book" -> ResolutionSelfTest.runBook(source.getServer());
                case "progress" -> ResolutionSelfTest.runProgress(source.getServer());
                case "reward" -> ResolutionSelfTest.runReward(source.getServer());
                case "creative_tab" -> ResolutionSelfTest.runCreativeTab(source.getServer());
                case "all" -> {
                    ResolutionSelfTest.runBook(source.getServer());
                    ResolutionSelfTest.runProgress(source.getServer());
                    ResolutionSelfTest.runReward(source.getServer());
                    ResolutionSelfTest.runCreativeTab(source.getServer());
                }
                default -> throw new IllegalArgumentException("Unknown test: " + test);
            }
            String marker = switch (test) {
                case "book" -> "FRESHSTART_BOOK_OK";
                case "progress" -> "FRESHSTART_PROGRESS_OK";
                case "reward" -> "FRESHSTART_REWARD_OK";
                case "creative_tab" -> "FRESHSTART_CREATIVE_TAB_OK";
                default -> "FRESHSTART_SELFTEST_OK";
            };
            source.sendSuccess(() -> Component.literal(marker + ": " + test + " checks passed"), false);
            return 1;
        } catch (RuntimeException exception) {
            source.sendFailure(Component.literal("FRESHSTART_SELFTEST_FAILED: " + exception.getMessage()));
            return 0;
        }
    }
}
