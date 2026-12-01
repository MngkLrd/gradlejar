package com.minemods.buildundo.command;

import com.mojang.authlib.GameProfile;
import com.minemods.buildundo.BuildUndo;
import com.minemods.buildundo.history.UndoManager;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = BuildUndo.MOD_ID)
public final class UndoCommands {
    private UndoCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("buildundo")
                .then(Commands.literal("undo").executes(c -> run(c.getSource(), true)))
                .then(Commands.literal("redo").executes(c -> run(c.getSource(), false)))
                .then(Commands.literal("status").executes(c -> status(c.getSource())))
                .then(Commands.literal("selftest").requires(s -> s.hasPermission(2))
                        .executes(c -> test(c.getSource()))));
    }

    private static int run(CommandSourceStack source, boolean undo) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        UndoManager.Result result = undo ? UndoManager.undo(player) : UndoManager.redo(player);
        if (result.success) source.sendSuccess(() -> Component.literal(result.message), false);
        else source.sendFailure(Component.literal(result.message));
        return result.success ? 1 : 0;
    }

    private static int status(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        source.sendSuccess(() -> Component.literal("Build Undo history is session-only."), false);
        return 1;
    }

    private static int test(CommandSourceStack source) {
        try {
            GameProfile profile = new GameProfile(
                    UUID.nameUUIDFromBytes("buildundo-selftest".getBytes(StandardCharsets.UTF_8)), "BuildUndoTest");
            ServerPlayer fake = FakePlayerFactory.get(source.getLevel(), profile);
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
}
