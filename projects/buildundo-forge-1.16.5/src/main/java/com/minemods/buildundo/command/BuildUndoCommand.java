package com.minemods.buildundo.command;

import com.mojang.authlib.GameProfile;
import com.minemods.buildundo.history.UndoManager;
import java.util.UUID;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.util.FakePlayerFactory;

public final class BuildUndoCommand extends CommandBase {
    @Override public String getName() { return "buildundo"; }
    @Override public String getUsage(ICommandSender sender) { return "/buildundo <undo|redo|status|selftest>"; }
    @Override public int getRequiredPermissionLevel() { return 0; }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 0) throw new WrongUsageException(getUsage(sender));
        String action = args[0].toLowerCase();

        if ("selftest".equals(action)) {
            if (!sender.canUseCommand(2, getName())) throw new CommandException("Operator permission is required.");
            ServerWorld world = server.getWorld(World.OVERWORLD);
            ServerPlayerEntity fake = FakePlayerFactory.get(world,
                    new GameProfile(UUID.nameUUIDFromBytes("buildundo-selftest".getBytes()), "BuildUndoTest"));
            fake.setPosition(128.5, 250.0, 128.5);
            UndoManager.Result result = UndoManager.selfTest(fake);
            sender.sendMessage(new StringTextComponent(result.message));
            if (!result.success) throw new CommandException(result.message);
            return;
        }

        if (!(sender.getCommandSenderEntity() instanceof ServerPlayerEntity)) {
            throw new CommandException("This action requires a player.");
        }
        ServerPlayerEntity player = (ServerPlayerEntity) sender.getCommandSenderEntity();
        if ("undo".equals(action) || "redo".equals(action)) {
            UndoManager.Result result = "undo".equals(action)
                    ? UndoManager.undo(player) : UndoManager.redo(player);
            sender.sendMessage(new StringTextComponent(result.message));
            if (!result.success) throw new CommandException(result.message);
            return;
        }
        if ("status".equals(action)) {
            sender.sendMessage(new StringTextComponent("Build Undo history is session-only."));
            return;
        }
        throw new WrongUsageException(getUsage(sender));
    }
}
