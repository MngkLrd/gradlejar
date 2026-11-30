package dev.minemods.culinary.registry;
import dev.minemods.culinary.WorldLogicCulinary;
import dev.minemods.culinary.blockentity.CookingPotBlockEntity;
import dev.minemods.culinary.blockentity.CuttingBoardBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, WorldLogicCulinary.MOD_ID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CuttingBoardBlockEntity>> CUTTING_BOARD =
            BLOCK_ENTITIES.register("cutting_board", () -> BlockEntityType.Builder.of(
                    CuttingBoardBlockEntity::new, ModBlocks.CUTTING_BOARD.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CookingPotBlockEntity>> COOKING_POT =
            BLOCK_ENTITIES.register("cooking_pot", () -> BlockEntityType.Builder.of(
                    CookingPotBlockEntity::new, ModBlocks.COOKING_POT.get()).build(null));
    private ModBlockEntities() {}
}
