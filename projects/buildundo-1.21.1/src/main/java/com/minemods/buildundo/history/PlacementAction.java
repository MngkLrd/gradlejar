package com.minemods.buildundo.history;

import java.util.List;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public record PlacementAction(
        ResourceKey<Level> dimension,
        List<PlacementChange> changes,
        ItemStack item,
        boolean creativePlacement
) {
    public PlacementAction {
        changes = List.copyOf(changes);
        item = item.copy();
        item.setCount(1);
    }
}
