package dev.minemods.culinary.block;
import com.mojang.serialization.MapCodec;
import dev.minemods.culinary.api.CulinaryApi;
import dev.minemods.culinary.api.CulinaryApi.CuttingResult;
import dev.minemods.culinary.api.CulinaryApi.Preparation;
import dev.minemods.culinary.api.CulinaryApi.ProductKind;
import dev.minemods.culinary.blockentity.CuttingBoardBlockEntity;
import dev.minemods.culinary.gameplay.CuttingRecipes;
import dev.minemods.culinary.registry.CulinaryTags;
import dev.minemods.culinary.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Optional;

public final class CuttingBoardBlock extends BaseEntityBlock {
    public static final MapCodec<CuttingBoardBlock> CODEC = simpleCodec(CuttingBoardBlock::new);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 3, 16);
    public CuttingBoardBlock(Properties properties) { super(properties); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CuttingBoardBlockEntity(pos, state);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CuttingBoardBlockEntity board) || board.isEmpty()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            ItemStack taken = board.removeItem(0, 1);
            if (!taken.isEmpty() && !player.getInventory().add(taken)) player.drop(taken, false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CuttingBoardBlockEntity board))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (CulinaryTags.isKnife(held)) {
            if (board.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            ItemStack input = board.ingredient().copyWithCount(1);
            Optional<CuttingResult> result = CulinaryApi.previewCut(input, held);
            if (result.isEmpty()) result = CuttingRecipes.find(input);
            if (result.isEmpty()) {
                player.displayClientMessage(Component.translatable("message.worldlogic_culinary.no_cut_recipe"), true);
                return ItemInteractionResult.SUCCESS;
            }
            CuttingResult cutting = result.get();
            board.removeItem(0, 1);
            for (ItemStack rawOutput : cutting.outputs()) {
                ItemStack output = rawOutput;
                if (!cutting.preserveOutputMetadata()) {
                    output = CulinaryApi.withFoodComposition(output, List.of(input.copy()), 1,
                            Preparation.RAW, ProductKind.PREPARED_INGREDIENT, cutting.recipeId());
                }
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.24, pos.getZ() + 0.5, output);
            }
            if (!player.getAbilities().instabuild) {
                held.hurtAndBreak(cutting.toolDamage(), player,
                        hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }
            level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.8F, 1.05F);
            return ItemInteractionResult.SUCCESS;
        }
        if (!CulinaryTags.isFoodIngredient(held) || !board.isEmpty())
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            board.setItem(0, held.copyWithCount(1));
            if (!player.getAbilities().instabuild) held.shrink(1);
        }
        return ItemInteractionResult.SUCCESS;
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof CuttingBoardBlockEntity board)
            Containers.dropContents(level, pos, board);
        super.onRemove(state, level, pos, next, moving);
    }
}
