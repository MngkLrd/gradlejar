package com.minemods.buildundo;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(BuildUndo.MOD_ID)
public final class BuildUndo {
    public static final String MOD_ID = "buildundo";

    public BuildUndo(IEventBus modEventBus) {
        // Event handlers are registered through @EventBusSubscriber.
    }
}
