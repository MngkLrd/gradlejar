package dev.minemods.riverweir.logic;

import dev.minemods.riverweir.RiverWeirMod;
import dev.minemods.riverweir.block.WeirNetBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Handles sneak-use with a repair net before normal block interaction is dispatched. */
@EventBusSubscriber(modid = RiverWeirMod.ID, bus = EventBusSubscriber.Bus.GAME)
public final class WeirMaintenanceEvents {
    private WeirMaintenanceEvents() {}

    @SubscribeEvent
    public static void repair(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntity().isShiftKeyDown() || !WeirLogic.isJuteNet(event.getItemStack())) {
            return;
        }
        var level = event.getLevel();
        var state = level.getBlockState(event.getPos());
        boolean stake = state.is(RiverWeirMod.POST.get());
        if (!stake && !state.is(RiverWeirMod.NET.get())) {
            return;
        }
        if (level instanceof ServerLevel server) {
            BlockPos post = stake ? event.getPos()
                : WeirLogic.findLinkedPost(server, event.getPos(), state.getValue(WeirNetBlock.AXIS));
            if (post != null) {
                WeirLogic.repair(server, post, event.getEntity(), event.getHand());
            }
        }
        event.setCanceled(true);
    }
}
