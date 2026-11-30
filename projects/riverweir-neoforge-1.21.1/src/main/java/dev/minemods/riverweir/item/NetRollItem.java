package dev.minemods.riverweir.item;

import dev.minemods.riverweir.RiverWeirMod;
import dev.minemods.riverweir.logic.WeirLogic;
import dev.minemods.riverweir.logic.WeirTier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import java.util.List;

public final class NetRollItem extends Item {
    private final WeirTier tier;

    public NetRollItem(WeirTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.riverweir.dimensions_tier", 4, tier.panelHeight)
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.riverweir.capacity", stack.getCount(),
                Math.min(tier.maxSpan, stack.getCount() * 4), tier.panelHeight)
            .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.riverweir.area", stack.getCount() * 4 * tier.panelHeight)
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.riverweir.tier_limits", tier.maxSpan, tier.maxDepth)
            .withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!level.getBlockState(pos).is(RiverWeirMod.POST.get())) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.FAIL;
        }

        String key = "RiverWeirFirst";
        String worldKey = "RiverWeirDim";
        String dimension = level.dimension().location().toString();
        var data = player.getPersistentData();

        if (player.isShiftKeyDown()) {
            data.remove(key);
            data.remove(worldKey);
            player.displayClientMessage(Component.translatable("message.riverweir.cancel"), true);
            return InteractionResult.CONSUME;
        }
        if (data.contains(key) && !level.hasChunkAt(BlockPos.of(data.getLong(key)))) {
            data.remove(key);
            data.remove(worldKey);
        }
        if (!data.contains(key) || !dimension.equals(data.getString(worldKey))) {
            data.putLong(key, pos.asLong());
            data.putString(worldKey, dimension);
            player.displayClientMessage(Component.translatable("message.riverweir.first", WeirLogic.countRolls(player, tier)), true);
            return InteractionResult.CONSUME;
        }
        BlockPos first = BlockPos.of(data.getLong(key));
        if (first.equals(pos)) {
            data.remove(key);
            data.remove(worldKey);
            player.displayClientMessage(Component.translatable("message.riverweir.cancel"), true);
            return InteractionResult.CONSUME;
        }
        if (WeirLogic.connect((ServerLevel) level, first, pos, player, tier)) {
            data.remove(key);
            data.remove(worldKey);
        }
        return InteractionResult.CONSUME;
    }
}
