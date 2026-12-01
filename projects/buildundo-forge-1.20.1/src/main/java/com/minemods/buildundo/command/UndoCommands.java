package com.minemods.buildundo.command;

import com.mojang.authlib.GameProfile;
import com.minemods.buildundo.BuildUndo;
import com.minemods.buildundo.history.UndoManager;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

@Mod.EventBusSubscriber(modid = BuildUndo.MOD_ID)
public final class UndoCommands {
    private UndoCommands() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("buildundo")
                        .then(Commands.literal("undo").executes(context -> run(context.getSource(), true)))
                        .then(Commands.literal("redo").executes(context -> run(context.getSource(), false)))
                        .then(Commands.literal("status").executes(context -> status(context.getSource())))
                        .then(Commands.literal("selftest")
                                .requires(source -> source.hasPermission(2))
                                .executes(context -> test(context.getSource())))
        );
    }

    private static int run(CommandSourceStack source, boolean undo)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        UndoManager.Result result = undo ? UndoManager.undo(player) : UndoManager.redo(player);
        if (result.success) source.sendSuccess(() -> Component.literal(result.message), false);
        else source.sendFailure(Component.literal(result.message));
        return result.success ? 1 : 0;
    }

    private static int status(CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        source.sendSuccess(() -> Component.literal("Build Undo history is session-only."), false);
        return 1;
    }

    private static int test(CommandSourceStack source) {
        try {
            GameProfile profile = new GameProfile(
                    UUID.nameUUIDFromBytes("buildundo-selftest".getBytes(StandardCharsets.UTF_8)), "BuildUndoTest");
            ServerPlayer fake = net.minecraftforge.common.util.FakePlayerFactory.get(source.getLevel(), profile);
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
