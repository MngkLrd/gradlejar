package dev.minemods.riverweir.block;

import dev.minemods.riverweir.logic.WeirLogic;
import dev.minemods.riverweir.logic.WeirTier;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraft.block.state.BlockFaceShape;

public final class WeirNetBlock extends Block {
    public static final PropertyEnum<EnumFacing.Axis> AXIS =
        PropertyEnum.create("axis", EnumFacing.Axis.class, EnumFacing.Axis.X, EnumFacing.Axis.Z);
    public static final PropertyInteger STAGE = PropertyInteger.create("stage", 0, 2);
    public static final PropertyBool EDGE = PropertyBool.create("edge");

    private final WeirTier tier;
    private final boolean caught;
    private static final AxisAlignedBB X_SHAPE = new AxisAlignedBB(0, 0, 7.0 / 16.0, 1, 1, 9.0 / 16.0);
    private static final AxisAlignedBB Z_SHAPE = new AxisAlignedBB(7.0 / 16.0, 0, 0, 9.0 / 16.0, 1, 1);

    public WeirNetBlock(WeirTier tier, boolean caught) {
        super(Material.CLOTH);
        this.tier = tier;
        this.caught = caught;
        setHardness(0.35f);
        setResistance(0.35f);
        setSoundType(net.minecraft.block.SoundType.CLOTH);
        setDefaultState(blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.X)
            .withProperty(STAGE, 0).withProperty(EDGE, false));
    }

    public WeirTier getTier() { return tier; }
    public boolean isCaught() { return caught; }

    @Override protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, AXIS, STAGE, EDGE);
    }

    @Override public IBlockState getStateFromMeta(int meta) {
        int stage = (meta >> 1) & 3;
        return getDefaultState()
            .withProperty(AXIS, (meta & 1) == 0 ? EnumFacing.Axis.X : EnumFacing.Axis.Z)
            .withProperty(STAGE, Math.min(2, stage))
            .withProperty(EDGE, (meta & 8) != 0);
    }

    @Override public int getMetaFromState(IBlockState state) {
        return (state.getValue(AXIS) == EnumFacing.Axis.Z ? 1 : 0)
            | (state.getValue(STAGE) << 1) | (state.getValue(EDGE) ? 8 : 0);
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.getValue(AXIS) == EnumFacing.Axis.X ? X_SHAPE : Z_SHAPE;
    }

    @Override public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return state.getValue(STAGE) >= 2 ? null : getBoundingBox(state, world, pos);
    }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.MODEL; }

    @SideOnly(Side.CLIENT)
    @Override public BlockRenderLayer getRenderLayer() { return BlockRenderLayer.CUTOUT; }

    @Override public ItemStack getPickBlock(IBlockState state, RayTraceResult target, World world, BlockPos pos, EntityPlayer player) {
        return new ItemStack(tier.getRollItem());
    }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
        EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        if (!world.isRemote && world instanceof WorldServer) {
            BlockPos post = WeirLogic.findLinkedPost((WorldServer)world, pos, state.getValue(AXIS));
            if (post != null) {
                ItemStack held = player.getHeldItem(hand);
                if (player.isSneaking() && WeirLogic.isJuteNet(held))
                    WeirLogic.repair((WorldServer)world, post, player, hand);
                else if (player.isSneaking() && held.isEmpty())
                    WeirLogic.clean((WorldServer)world, post, player);
                else if (WeirLogic.isBait(held))
                    WeirLogic.addBait((WorldServer)world, post, player, hand);
                else
                    WeirLogic.openMenu(world, post, player);
            }
        }
        return true;
    }

    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && world instanceof WorldServer && !WeirLogic.isDismantling())
            WeirLogic.onPanelBroken((WorldServer)world, pos, state.getValue(AXIS));
        super.breakBlock(world, pos, state);
    }

    @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }
}
