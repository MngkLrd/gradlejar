package dev.minemods.riverweir.item;

import dev.minemods.riverweir.RiverWeirMod;
import dev.minemods.riverweir.logic.WeirLogic;
import dev.minemods.riverweir.logic.WeirTier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.IBlockAccess;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraft.util.text.translation.I18n;
import java.util.List;

public final class NetRollItem extends Item {
    private final WeirTier tier;

    public NetRollItem(WeirTier tier, String registryName) {
        this.tier = tier;
        setRegistryName(RiverWeirMod.ID, registryName);
        setUnlocalizedName(RiverWeirMod.ID + "." + registryName);
        setCreativeTab(RiverWeirMod.TAB);
        setMaxStackSize(64);
    }

    public WeirTier getTier() { return tier; }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
                                      net.minecraft.util.EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (world.getBlockState(pos).getBlock() != RiverWeirMod.POST) return EnumActionResult.PASS;
        if (world.isRemote) return EnumActionResult.SUCCESS;

        NBTTagCompound data = player.getEntityData();
        final String firstKey = "RiverWeirFirst";
        final String dimKey = "RiverWeirDimension";
        if (player.isSneaking()) {
            data.removeTag(firstKey);
            data.removeTag(dimKey);
            player.sendStatusMessage(new TextComponentTranslation("message.riverweir.cancel"), true);
            return EnumActionResult.SUCCESS;
        }

        String dimension = String.valueOf(world.provider.getDimension());
        if (data.hasKey(firstKey) && !dimension.equals(data.getString(dimKey))) {
            data.removeTag(firstKey);
            data.removeTag(dimKey);
        }
        if (!data.hasKey(firstKey)) {
            data.setLong(firstKey, pos.toLong());
            data.setString(dimKey, dimension);
            player.sendStatusMessage(new TextComponentTranslation("message.riverweir.first",
                WeirLogic.countRolls(player, tier)), true);
            return EnumActionResult.SUCCESS;
        }

        BlockPos first = BlockPos.fromLong(data.getLong(firstKey));
        if (first.equals(pos)) {
            data.removeTag(firstKey);
            data.removeTag(dimKey);
            player.sendStatusMessage(new TextComponentTranslation("message.riverweir.cancel"), true);
            return EnumActionResult.SUCCESS;
        }
        if (WeirLogic.connect((WorldServer)world, first, pos, player, tier)) {
            data.removeTag(firstKey);
            data.removeTag(dimKey);
        }
        return EnumActionResult.SUCCESS;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addInformation(ItemStack stack, World world, List<String> tooltip, ITooltipFlag flag) {
        tooltip.add(I18n.format("tooltip.riverweir.dimensions_tier", 4, tier.panelHeight));
        tooltip.add(I18n.format("tooltip.riverweir.capacity", stack.getCount(),
            Math.min(tier.maxSpan, stack.getCount() * 4), tier.panelHeight));
        tooltip.add(I18n.format("tooltip.riverweir.area", stack.getCount() * 4 * tier.panelHeight));
        tooltip.add(I18n.format("tooltip.riverweir.tier_limits", tier.maxSpan, tier.maxDepth));
    }
}
