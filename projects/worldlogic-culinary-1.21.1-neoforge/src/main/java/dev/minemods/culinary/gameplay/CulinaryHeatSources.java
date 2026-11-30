package dev.minemods.culinary.gameplay;
import dev.minemods.culinary.block.StoveBlock;
import dev.minemods.culinary.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
public final class CulinaryHeatSources {
    public static boolean isHeatSource(Level level, BlockPos pos) { return isHeatSource(level.getBlockState(pos)); }
    public static boolean isHeatSource(BlockState state) {
        if (state.is(ModBlocks.STOVE.get())) return state.getValue(StoveBlock.LIT);
        if (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE)) return state.getValue(CampfireBlock.LIT);
        if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.LAVA) || state.is(Blocks.MAGMA_BLOCK)) return true;
        return (state.is(Blocks.FURNACE) || state.is(Blocks.BLAST_FURNACE) || state.is(Blocks.SMOKER))
                && state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT);
    }
    private CulinaryHeatSources() {}
}
