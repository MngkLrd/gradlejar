package dev.minemods.culinary.registry;
import dev.minemods.culinary.WorldLogicCulinary;
import dev.minemods.culinary.block.CookingPotBlock;
import dev.minemods.culinary.block.CuttingBoardBlock;
import dev.minemods.culinary.block.StoveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(WorldLogicCulinary.MOD_ID);
    public static final DeferredBlock<Block> CUTTING_BOARD = BLOCKS.register("cutting_board",
            () -> new CuttingBoardBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.2F).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredBlock<Block> STOVE = BLOCKS.register("stove",
            () -> new StoveBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3.5F).sound(SoundType.COPPER)
                    .lightLevel(state -> state.getValue(StoveBlock.LIT) ? 13 : 0)));
    public static final DeferredBlock<Block> COOKING_POT = BLOCKS.register("cooking_pot",
            () -> new CookingPotBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.0F).sound(SoundType.COPPER).noOcclusion()));
    private ModBlocks() {}
}
