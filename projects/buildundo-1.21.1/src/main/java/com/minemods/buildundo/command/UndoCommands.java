package com.minemods.buildundo.command;

import com.minemods.buildundo.history.UndoManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class UndoCommands {
    private UndoCommands() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("buildundo")
                        .then(Commands.literal("undo").executes(context -> runPlayerAction(context.getSource(), true)))
                        .then(Commands.literal("redo").executes(context -> runPlayerAction(context.getSource(), false)))
                        .then(Commands.literal("status").executes(context -> showStatus(context.getSource())))
                        .then(Commands.literal("selftest")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> runSelfTest(context.getSource())))
        );
    }

    private static int runPlayerAction(CommandSourceStack source, boolean undo) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        UndoManager.Result result = undo ? UndoManager.undo(player) : UndoManager.redo(player);
        if (result.success()) {
            source.sendSuccess(() -> Component.literal(result.message()), false);
            return 1;
        }
        source.sendFailure(Component.literal(result.message()));
        return 0;
    }

    private static int showStatus(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        int undo = UndoManager.undoCount(player);
        int redo = UndoManager.redoCount(player);
        source.sendSuccess(() -> Component.literal("Build Undo history: " + undo + " undo / " + redo + " redo."), false);
        return 1;
    }

    private static int runSelfTest(CommandSourceStack source) {
        try {
            UndoSelfTest.run(source.getServer());
            source.sendSuccess(() -> Component.literal(
                    "BUILD_UNDO_SELFTEST_OK: placement, undo, redo, conflict guard, per-player isolation"
            ), false);
            return 1;
        } catch (RuntimeException exception) {
            source.sendFailure(Component.literal("BUILD_UNDO_SELFTEST_FAILED: " + exception.getMessage()));
            return 0;
        }
    }
}
