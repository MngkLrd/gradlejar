package dev.minemods.riverweir.block;

import dev.minemods.riverweir.RiverWeirMod;
import dev.minemods.riverweir.blockentity.WeirPostTileEntity;
import dev.minemods.riverweir.item.NetRollItem;
import dev.minemods.riverweir.logic.WeirLogic;
import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyDirection;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockRenderLayer;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeModContainer;
import net.minecraft.block.state.BlockFaceShape;

public final class WeirPostBlock extends BlockContainer {
    public static final PropertyDirection FACING = PropertyDirection.create("facing", EnumFacing.Plane.HORIZONTAL);
    public static final PropertyBool CONNECTED = PropertyBool.create("connected");
    public static final PropertyBool WATERLOGGED = PropertyBool.create("waterlogged");
    private static final AxisAlignedBB SHAPE = new AxisAlignedBB(5.0 / 16.0, 0, 5.0 / 16.0, 11.0 / 16.0, 1, 11.0 / 16.0);

    public WeirPostBlock() {
        super(Material.WOOD);
        setHardness(1.7f);
        setResistance(1.7f);
        setSoundType(net.minecraft.block.SoundType.WOOD);
        setDefaultState(blockState.getBaseState().withProperty(FACING, EnumFacing.NORTH)
            .withProperty(CONNECTED, false).withProperty(WATERLOGGED, false));
    }

    @Override protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, FACING, CONNECTED, WATERLOGGED);
    }

    @Override public IBlockState getStateFromMeta(int meta) {
        return getDefaultState().withProperty(FACING, EnumFacing.byHorizontalIndex(meta & 3))
            .withProperty(CONNECTED, (meta & 4) != 0).withProperty(WATERLOGGED, (meta & 8) != 0);
    }

    @Override public int getMetaFromState(IBlockState state) {
        return state.getValue(FACING).getHorizontalIndex()
            | (state.getValue(CONNECTED) ? 4 : 0)
            | (state.getValue(WATERLOGGED) ? 8 : 0);
    }

    @Override public IBlockState withRotation(IBlockState state, Rotation rotation) {
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override public IBlockState withMirror(IBlockState state, Mirror mirror) {
        return state.withRotation(mirror.toRotation(state.getValue(FACING)));
    }

    @Override public IBlockState getStateForPlacement(World world, BlockPos pos, EnumFacing facing,
        float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand) {
        boolean water = world.getBlockState(pos).getMaterial() == Material.WATER;
        return getDefaultState().withProperty(FACING, placer.getHorizontalFacing())
            .withProperty(WATERLOGGED, water);
    }

    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        return SHAPE;
    }

    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public EnumBlockRenderType getRenderType(IBlockState state) { return EnumBlockRenderType.MODEL; }

    @Override public TileEntity createNewTileEntity(World world, int meta) {
        return new WeirPostTileEntity();
    }

    @Override public boolean onBlockActivated(World world, BlockPos pos, IBlockState state, EntityPlayer player,
        EnumHand hand, EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack held = player.getHeldItem(hand);
        if (!held.isEmpty() && held.getItem() instanceof NetRollItem) return false;
        if (!world.isRemote && world instanceof WorldServer) {
            if (player.isSneaking() && WeirLogic.isJuteNet(held)) {
                WeirLogic.repair((WorldServer)world, pos, player, hand);
            } else if (player.isSneaking() && held.isEmpty()) {
                WeirLogic.clean((WorldServer)world, pos, player);
            } else if (WeirLogic.isBait(held)) {
                WeirLogic.addBait((WorldServer)world, pos, player, hand);
            } else {
                WeirLogic.openMenu(world, pos, player);
            }
        }
        return true;
    }

    @Override public void breakBlock(World world, BlockPos pos, IBlockState state) {
        if (!world.isRemote && world instanceof WorldServer) WeirLogic.dismantle((WorldServer)world, pos);
        super.breakBlock(world, pos, state);
    }

    @Override public BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing face) {
        return BlockFaceShape.UNDEFINED;
    }
}
