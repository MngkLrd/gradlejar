package com.minemods.buildundo.history;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public record PlacementChange(BlockPos pos, BlockState before, BlockState after) {
    public PlacementChange {
        pos = pos.immutable();
    }
}
