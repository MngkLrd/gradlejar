package com.minemods.freshstart;

import com.minemods.freshstart.registry.ModCreativeTabs;
import com.minemods.freshstart.registry.ModItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(FreshStart.MOD_ID)
public final class FreshStart {
    public static final String MOD_ID = "freshstart";

    public FreshStart(IEventBus modEventBus) {
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
    }
}
