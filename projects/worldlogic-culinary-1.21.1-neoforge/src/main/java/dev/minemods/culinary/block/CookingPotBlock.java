package dev.minemods.culinary.block;
import com.mojang.serialization.MapCodec;
import dev.minemods.culinary.blockentity.CookingPotBlockEntity;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public final class CookingPotBlock extends BaseEntityBlock {
    public static final MapCodec<CookingPotBlock> CODEC = simpleCodec(CookingPotBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(box(2, 0, 2, 14, 10, 14), box(1, 9, 1, 15, 12, 15),
            box(0, 7, 5, 2, 9, 11), box(14, 7, 5, 16, 9, 11));
    public CookingPotBlock(Properties properties) { super(properties); }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CookingPotBlockEntity(pos, state); }
    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.COOKING_POT.get(), CookingPotBlockEntity::serverTick);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof CookingPotBlockEntity pot && !level.isClientSide) player.openMenu(pot);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CookingPotBlockEntity pot)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (held.is(Items.WATER_BUCKET)) {
            if (!level.isClientSide) {
                if (pot.addWater(3)) {
                    if (!player.getAbilities().instabuild) {
                        if (held.getCount() == 1) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                        else {
                            held.shrink(1);
                            ItemStack bucket = new ItemStack(Items.BUCKET);
                            if (!player.getInventory().add(bucket)) player.drop(bucket, false);
                        }
                        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.8F, 1.0F);
                    }
                } else player.displayClientMessage(Component.translatable("message.worldlogic_culinary.pot_water_full"), true);
            }
            return ItemInteractionResult.SUCCESS;
        }
        if (held.is(Items.BOWL)) {
            if (!level.isClientSide) {
                ItemStack meal = pot.takeMeal();
                if (!meal.isEmpty()) {
                    if (!player.getAbilities().instabuild) held.shrink(1);
                    if (!player.getInventory().add(meal)) player.drop(meal, false);
                    level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8F, 1.0F);
                } else player.displayClientMessage(Component.translatable("message.worldlogic_culinary.pot_no_meal"), true);
            }
            return ItemInteractionResult.SUCCESS;
        }
        if (CulinaryTags.isFoodIngredient(held)) {
            if (!level.isClientSide) {
                if (pot.addIngredient(held)) {
                    if (!player.getAbilities().instabuild) held.shrink(1);
                } else player.displayClientMessage(Component.translatable("message.worldlogic_culinary.pot_full"), true);
            }
            return ItemInteractionResult.SUCCESS;
        }
        if (!level.isClientSide) player.openMenu(pot);
        return ItemInteractionResult.SUCCESS;
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof CookingPotBlockEntity pot)
            Containers.dropContents(level, pos, pot);
        super.onRemove(state, level, pos, next, moving);
    }
}
