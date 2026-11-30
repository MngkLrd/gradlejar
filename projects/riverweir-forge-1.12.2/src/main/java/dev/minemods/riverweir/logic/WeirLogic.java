package dev.minemods.riverweir.logic;

import dev.minemods.riverweir.RiverWeirMod;
import dev.minemods.riverweir.block.WeirNetBlock;
import dev.minemods.riverweir.block.WeirPostBlock;
import dev.minemods.riverweir.blockentity.WeirPostTileEntity;
import dev.minemods.riverweir.menu.GuiHandler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.inventory.InventoryHelper;
import net.minecraftforge.fluids.BlockFluidBase;

public final class WeirLogic {
    public static final int MIN_SPAN = 2;
    public static final int MAX_SPAN = 32;
    public static final int PANEL_WIDTH = 4;
    private static boolean dismantling;

    private WeirLogic() {}

    private static final class Survey {
        final int[] depths;
        final int[] kinds;
        final int[] metas;
        Survey(int[] depths, int[] kinds, int[] metas) {
            this.depths = depths;
            this.kinds = kinds;
            this.metas = metas;
        }
    }

    public static boolean isDismantling() { return dismantling; }

    private static WeirPostTileEntity post(World world, BlockPos pos) {
        if (world == null || !world.isBlockLoaded(pos)) return null;
        net.minecraft.tileentity.TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof WeirPostTileEntity) return (WeirPostTileEntity)tile;
        return null;
    }

    private static EnumFacing direction(BlockPos a, BlockPos b) {
        if (a.getY() != b.getY()) return null;
        if (a.getX() == b.getX() && a.getZ() != b.getZ())
            return a.getZ() < b.getZ() ? EnumFacing.SOUTH : EnumFacing.NORTH;
        if (a.getZ() == b.getZ() && a.getX() != b.getX())
            return a.getX() < b.getX() ? EnumFacing.EAST : EnumFacing.WEST;
        return null;
    }

    private static int span(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX()) + Math.abs(a.getZ() - b.getZ()) - 1;
    }

    private static BlockPos at(BlockPos start, EnumFacing dir, int length, int y) {
        return new BlockPos(start.getX() + dir.getXOffset() * length, y,
            start.getZ() + dir.getZOffset() * length);
    }

    private static void say(EntityPlayer player, String key, Object... args) {
        player.sendStatusMessage(new TextComponentTranslation(key, args), true);
    }

    public static int countRolls(EntityPlayer player, WeirTier tier) {
        int count = 0;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (tier.isRoll(stack)) count += stack.getCount();
        }
        return count;
    }

    private static void consumeRolls(EntityPlayer player, WeirTier tier, int amount) {
        for (int i = 0; i < player.inventory.getSizeInventory() && amount > 0; i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (!tier.isRoll(stack)) continue;
            int take = Math.min(amount, stack.getCount());
            stack.shrink(take);
            amount -= take;
        }
        player.inventory.markDirty();
    }

    private static boolean isFreeWater(WorldServer world, BlockPos pos) {
        if (!world.isBlockLoaded(pos)) return false;
        IBlockState state = world.getBlockState(pos);
        if (state.getMaterial() != Material.WATER) return false;
        if (state.getBlock() instanceof BlockLiquid)
            return state.getValue(BlockLiquid.LEVEL) == 0;
        if (state.getBlock() instanceof BlockFluidBase)
            return state.getBlock().getMetaFromState(state) == 0;
        return true;
    }

    private static int waterKind(IBlockState state) {
        ResourceLocation id = Block.REGISTRY.getNameForObject(state.getBlock());
        return id != null && "tfc".equals(id.getResourceDomain()) && "fresh_water".equals(id.getResourcePath()) ? 1 : 0;
    }

    private static Survey survey(WorldServer world, BlockPos from, EnumFacing dir, int width, int topY, int limit) {
        int[] depths = new int[width];
        int total = 0;
        for (int col = 0; col < width; col++) {
            int depth = 0;
            for (int d = 0; d < limit; d++) {
                BlockPos p = at(from, dir, col + 1, topY - d);
                if (!world.isBlockLoaded(p)) return null;
                if (isFreeWater(world, p)) {
                    depth++;
                } else {
                    if (world.getBlockState(p).getMaterial() == Material.WATER) return null;
                    break;
                }
            }
            if (depth == 0) return null;
            if (depth == limit && isFreeWater(world, at(from, dir, col + 1, topY - limit))) return null;
            depths[col] = depth;
            total += depth;
        }

        int[] kinds = new int[total];
        int[] metas = new int[total];
        int index = 0;
        for (int col = 0; col < width; col++) {
            for (int d = 0; d < depths[col]; d++) {
                IBlockState state = world.getBlockState(at(from, dir, col + 1, topY - d));
                kinds[index] = waterKind(state);
                metas[index] = state.getBlock().getMetaFromState(state);
                index++;
            }
        }
        return new Survey(depths, kinds, metas);
    }

    public static boolean connect(WorldServer world, BlockPos first, BlockPos second, EntityPlayer player, WeirTier tier) {
        WeirPostTileEntity a = post(world, first);
        WeirPostTileEntity b = post(world, second);
        if (a == null || b == null || world.getBlockState(first).getBlock() != RiverWeirMod.POST
            || world.getBlockState(second).getBlock() != RiverWeirMod.POST || a.other != null || b.other != null) {
            say(player, "message.riverweir.posts");
            return false;
        }
        EnumFacing dir = direction(first, second);
        int width = span(first, second);
        if (dir == null || width < MIN_SPAN || width > tier.maxSpan) {
            say(player, "message.riverweir.distance", tier.maxSpan);
            return false;
        }

        Survey survey = survey(world, first, dir, width, first.getY(), tier.maxDepth);
        int waterY = first.getY();
        if (survey == null) {
            survey = survey(world, first, dir, width, first.getY() - 1, tier.maxDepth);
            waterY = first.getY() - 1;
        }
        if (survey == null) {
            say(player, "message.riverweir.water", tier.maxDepth);
            return false;
        }

        int required = WeirMath.requiredRolls(survey.depths, PANEL_WIDTH, tier.panelHeight);
        int available = countRolls(player, tier);
        if (!player.capabilities.isCreativeMode && available < required) {
            say(player, "message.riverweir.rolls", required, available);
            return false;
        }

        int maxDepth = 0;
        for (int depth : survey.depths) maxDepth = Math.max(maxDepth, depth);
        if (!player.capabilities.isCreativeMode) consumeRolls(player, tier, required);

        a.link(second, true, waterY, survey.depths, required, tier, survey.kinds, survey.metas);
        b.link(first, false, waterY, survey.depths, required, tier, survey.kinds, survey.metas);
        setConnection(world, first, dir, true);
        setConnection(world, second, dir.getOpposite(), true);

        for (int col = 0; col < width; col++) {
            for (int d = 0; d < survey.depths[col]; d++) {
                BlockPos p = at(first, dir, col + 1, waterY - d);
                boolean edge = d == 0 || d == survey.depths[col] - 1;
                world.setBlockState(p, netState(dir.getAxis(), 0, edge, tier, false), 3);
            }
        }
        say(player, "message.riverweir.connected", width, maxDepth, required);
        return true;
    }

    private static void setConnection(World world, BlockPos pos, EnumFacing direction, boolean connected) {
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() == RiverWeirMod.POST) {
            world.setBlockState(pos, state.withProperty(WeirPostBlock.CONNECTED, connected)
                .withProperty(WeirPostBlock.FACING, direction), 3);
        }
    }

    private static WeirNetBlock netBlock(WeirTier tier, boolean caught) {
        switch (tier) {
            case BRONZE: return caught ? RiverWeirMod.NET_BRONZE_CAUGHT : RiverWeirMod.NET_BRONZE;
            case IRON: return caught ? RiverWeirMod.NET_IRON_CAUGHT : RiverWeirMod.NET_IRON;
            default: return caught ? RiverWeirMod.NET_JUTE_CAUGHT : RiverWeirMod.NET_JUTE;
        }
    }

    private static IBlockState netState(EnumFacing.Axis axis, int stage, boolean edge, WeirTier tier, boolean caught) {
        return netBlock(tier, caught).getDefaultState()
            .withProperty(WeirNetBlock.AXIS, axis)
            .withProperty(WeirNetBlock.STAGE, Math.max(0, Math.min(2, stage)))
            .withProperty(WeirNetBlock.EDGE, edge);
    }

    private static WeirPostTileEntity master(World world, BlockPos pos) {
        WeirPostTileEntity be = post(world, pos);
        if (be == null || be.other == null) return null;
        return be.master ? be : post(world, be.other);
    }

    public static BlockPos findLinkedPost(WorldServer world, BlockPos cell, EnumFacing.Axis axis) {
        EnumFacing[] scan = axis == EnumFacing.Axis.X
            ? new EnumFacing[]{EnumFacing.EAST, EnumFacing.WEST}
            : new EnumFacing[]{EnumFacing.NORTH, EnumFacing.SOUTH};
        for (EnumFacing toward : scan) {
            for (int gap = 1; gap <= MAX_SPAN + 1; gap++) {
                for (int rise = 0; rise <= 17; rise++) {
                    BlockPos candidate = cell.offset(toward, gap).up(rise);
                    WeirPostTileEntity endpoint = post(world, candidate);
                    if (endpoint == null || endpoint.other == null) continue;
                    WeirPostTileEntity be = master(world, candidate);
                    if (be == null || be.other == null) continue;
                    EnumFacing dir = direction(be.getPos(), be.other);
                    if (dir == null || dir.getAxis() != axis) continue;
                    int col = Math.abs(cell.getX() - be.getPos().getX())
                        + Math.abs(cell.getZ() - be.getPos().getZ()) - 1;
                    if (col < 0 || col >= span(be.getPos(), be.other)) continue;
                    int depth = be.netY - cell.getY();
                    if (depth < 0 || depth >= be.depthAt(col)) continue;
                    if (cell.equals(at(be.getPos(), dir, col + 1, cell.getY()))) return be.getPos();
                }
            }
        }
        return null;
    }

    public static boolean isJuteNet(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        ResourceLocation id = Item.REGISTRY.getNameForObject(stack.getItem());
        return (id != null && id.equals(new ResourceLocation("tfc", "crop/product/jute_net")))
            || stack.getItem() == RiverWeirMod.NET_TWINE;
    }

    public static boolean isBait(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (item == Items.FISH || item == Items.ROTTEN_FLESH || item == Items.WHEAT_SEEDS) return true;
        ResourceLocation id = Item.REGISTRY.getNameForObject(item);
        return id != null && "tfc".equals(id.getResourceDomain()) && id.getResourcePath().startsWith("food/fish");
    }

    public static void repair(WorldServer world, BlockPos pos, EntityPlayer player, net.minecraft.util.EnumHand hand) {
        WeirPostTileEntity be = master(world, pos);
        if (be == null || be.wear <= 0) return;
        ItemStack material = player.getHeldItem(hand);
        if (!isJuteNet(material)) return;
        EnumFacing dir = direction(be.getPos(), be.other);
        if (dir == null) return;
        int count = span(be.getPos(), be.other);
        for (int col = 0; col < count; col++) {
            for (int d = 0; d < be.depthAt(col); d++) {
                BlockPos p = at(be.getPos(), dir, col + 1, be.netY - d);
                if (!world.isBlockLoaded(p)) return;
                IBlockState state = world.getBlockState(p);
                if (!(state.getBlock() instanceof WeirNetBlock) && !isFreeWater(world, p)) {
                    say(player, "message.riverweir.repair_blocked");
                    return;
                }
            }
        }
        if (!player.capabilities.isCreativeMode) material.shrink(1);
        be.wear = Math.max(0, be.wear - Math.max(40, be.getTier().endurance / 3));
        be.markDirty();
        updateNet(world, be, true);
        say(player, "message.riverweir.repaired");
    }

    public static void addBait(WorldServer world, BlockPos pos, EntityPlayer player, net.minecraft.util.EnumHand hand) {
        WeirPostTileEntity be = master(world, pos);
        if (be == null || be.baitCharges >= 16) return;
        ItemStack item = player.getHeldItem(hand);
        if (!isBait(item)) return;
        if (!player.capabilities.isCreativeMode) item.shrink(1);
        be.baitCharges = Math.min(16, be.baitCharges + 4);
        be.markDirty();
        say(player, "message.riverweir.bait", be.baitCharges);
    }

    public static void clean(WorldServer world, BlockPos pos, EntityPlayer player) {
        WeirPostTileEntity be = master(world, pos);
        if (be == null) return;
        if (be.clog == 0) {
            say(player, "message.riverweir.clean_already");
            return;
        }
        be.clog = 0;
        be.markDirty();
        say(player, "message.riverweir.cleaned");
    }

    public static void openMenu(World world, BlockPos pos, EntityPlayer player) {
        WeirPostTileEntity be = master(world, pos);
        if (be == null || be.other == null) {
            say(player, "message.riverweir.unlinked");
            return;
        }
        player.openGui(RiverWeirMod.INSTANCE, GuiHandler.ID, world,
            be.getPos().getX(), be.getPos().getY(), be.getPos().getZ());
    }

    private static void setNetStateInternal(WorldServer world, BlockPos pos, IBlockState state) {
        boolean previous = dismantling;
        dismantling = true;
        try {
            world.setBlockState(pos, state, 3);
        } finally {
            dismantling = previous;
        }
    }

    private static void restorePanelWater(WorldServer world, WeirPostTileEntity be, BlockPos pos) {
        EnumFacing dir = direction(be.getPos(), be.other);
        if (dir == null) return;
        int col = Math.abs(pos.getX() - be.getPos().getX()) + Math.abs(pos.getZ() - be.getPos().getZ()) - 1;
        int depth = be.netY - pos.getY();
        if (col < 0 || col >= be.columnDepths.length || depth < 0 || depth >= be.depthAt(col)) return;
        int index = be.waterIndex(col, depth);
        int kind = index < be.waterKinds.length ? be.waterKinds[index] : 0;
        int meta = index < be.waterMetas.length ? be.waterMetas[index] : 0;
        Block restore = kind == 1 ? Block.REGISTRY.getObject(new ResourceLocation("tfc", "fresh_water")) : Blocks.WATER;
        if (restore == null || restore == Blocks.AIR) restore = Blocks.WATER;
        world.setBlockState(pos, restore.getStateFromMeta(meta), 3);
    }

    public static void onPanelBroken(WorldServer world, BlockPos pos, EnumFacing.Axis axis) {
        if (!world.isAirBlock(pos)) return;
        BlockPos post = findLinkedPost(world, pos, axis);
        if (post == null) {
            world.setBlockState(pos, Blocks.WATER.getDefaultState(), 3);
            return;
        }
        WeirPostTileEntity be = master(world, post);
        if (be == null) {
            world.setBlockState(pos, Blocks.WATER.getDefaultState(), 3);
            return;
        }
        restorePanelWater(world, be, pos);
        damage(world, be, be.getTier().endurance);
    }

    public static void tear(WorldServer world, BlockPos pos, EnumFacing.Axis axis) {
        BlockPos post = findLinkedPost(world, pos, axis);
        if (post == null) return;
        WeirPostTileEntity be = master(world, post);
        if (be != null) damage(world, be, be.getTier().endurance);
    }

    public static void damage(WorldServer world, WeirPostTileEntity be, int amount) {
        int before = WeirMath.stage(be.wear, be.getTier().endurance);
        be.wear = Math.min(be.getTier().endurance, be.wear + amount);
        be.markDirty();
        if (before != WeirMath.stage(be.wear, be.getTier().endurance)) updateNet(world, be, false);
    }

    public static void setCatchVisual(WorldServer world, BlockPos pos, boolean caught) {
        if (pos == null || !world.isBlockLoaded(pos)) return;
        IBlockState state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof WeirNetBlock)) return;
        WeirNetBlock old = (WeirNetBlock)state.getBlock();
        IBlockState next = netState(state.getValue(WeirNetBlock.AXIS), state.getValue(WeirNetBlock.STAGE),
            state.getValue(WeirNetBlock.EDGE), old.getTier(), caught);
        if (state.getBlock() != next.getBlock()) setNetStateInternal(world, pos, next);
    }

    public static void dismantle(WorldServer world, BlockPos pos) {
        WeirPostTileEntity clicked = post(world, pos);
        if (clicked == null || clicked.other == null) return;
        WeirPostTileEntity origin = master(world, pos);
        if (origin == null || origin.other == null) return;
        boolean previous = dismantling;
        dismantling = true;
        try {
            BlockPos source = origin.getPos();
            BlockPos opposite = origin.other;
            EnumFacing dir = direction(source, opposite);
            if (dir == null) return;
            int count = span(source, opposite);
            int waterY = origin.netY;
            WeirTier tier = origin.getTier();
            int wearPercent = tier.endurance <= 0 ? 100 : (100 * origin.wear) / tier.endurance;
            int salvage = WeirMath.salvageRolls(origin.rollsUsed, wearPercent);
            int[] depths = origin.columnDepths.clone();
            int[] kinds = origin.waterKinds.clone();
            int[] metas = origin.waterMetas.clone();

            if (origin.catchMarker != null) setCatchVisual(world, origin.catchMarker, false);
            InventoryHelper.dropInventoryItems(world, source, origin);
            if (salvage > 0) InventoryHelper.spawnItemStack(world, source.getX()+0.5, source.getY()+0.5,
                source.getZ()+0.5, new ItemStack(tier.getRollItem(), salvage));

            WeirPostTileEntity endpoint = post(world, opposite);
            origin.clearLink();
            if (endpoint != null) endpoint.clearLink();
            setConnection(world, source, dir, false);
            setConnection(world, opposite, dir.getOpposite(), false);

            int index = 0;
            for (int col = 0; col < count && col < depths.length; col++) {
                for (int d = 0; d < depths[col]; d++) {
                    BlockPos panel = at(source, dir, col + 1, waterY - d);
                    if (world.isBlockLoaded(panel) && world.getBlockState(panel).getBlock() instanceof WeirNetBlock) {
                        int kind = index < kinds.length ? kinds[index] : 0;
                        int meta = index < metas.length ? metas[index] : 0;
                        Block restore = kind == 1 ? Block.REGISTRY.getObject(new ResourceLocation("tfc", "fresh_water")) : Blocks.WATER;
                        if (restore == null || restore == Blocks.AIR) restore = Blocks.WATER;
                        world.setBlockState(panel, restore.getStateFromMeta(meta), 3);
                    }
                    index++;
                }
            }
        } finally {
            dismantling = previous;
        }
    }

    private static void updateNet(WorldServer world, WeirPostTileEntity be, boolean rebuild) {
        if (be.other == null) return;
        EnumFacing dir = direction(be.getPos(), be.other);
        if (dir == null) return;
        int count = span(be.getPos(), be.other);
        int stage = WeirMath.stage(be.wear, be.getTier().endurance);
        for (int col = 0; col < count; col++) {
            for (int d = 0; d < be.depthAt(col); d++) {
                BlockPos p = at(be.getPos(), dir, col + 1, be.netY - d);
                if (!world.isBlockLoaded(p)) continue;
                IBlockState state = world.getBlockState(p);
                boolean isNet = state.getBlock() instanceof WeirNetBlock;
                if (!isNet && !(rebuild && isFreeWater(world, p))) continue;
                boolean edge = isNet ? state.getValue(WeirNetBlock.EDGE) : (d == 0 || d == be.depthAt(col)-1);
                boolean caught = be.catchMarker != null && be.catchMarker.equals(p);
                IBlockState wanted = netState(dir.getAxis(), stage, edge, be.getTier(), caught);
                if (!state.equals(wanted)) setNetStateInternal(world, p, wanted);
            }
        }
    }

    public static boolean isFishingEnvironment(WorldServer world, WeirPostTileEntity be) {
        if (be.other == null) return false;
        EnumFacing dir = direction(be.getPos(), be.other);
        if (dir == null) return false;
        int count = span(be.getPos(), be.other);
        if (count < MIN_SPAN || count > be.getTier().maxSpan) return false;
        for (int col = 0; col < count; col++) {
            BlockPos top = at(be.getPos(), dir, col + 1, be.netY);
            if (!world.isBlockLoaded(top) || !(world.getBlockState(top).getBlock() instanceof WeirNetBlock)) return false;
        }
        return true;
    }

    public static void serverTick(WorldServer world, WeirPostTileEntity be) {
        long now = world.getTotalWorldTime();
        if (be.other == null || !isValidPartner(world, be)) {
            if (be.other != null && world.isBlockLoaded(be.other)) dismantle(world, be.getPos());
            return;
        }
        if (be.catchMarker != null && now >= be.catchMarkerUntil) {
            setCatchVisual(world, be.catchMarker, false);
            be.catchMarker = null;
            be.catchMarkerUntil = 0;
            be.markDirty();
        }
        if (now - be.lastWear >= 2400L) {
            be.lastWear = now;
            damage(world, be, 1);
            if (world.rand.nextFloat() < 0.18f) be.clog = Math.min(100, be.clog + 1);
            be.markDirty();
        }
        if (be.wear >= be.getTier().endurance || be.clog >= 90
            || now - be.lastCatch < be.getTier().passiveCatchInterval
            || !isFishingEnvironment(world, be)) return;
        tryCatch(world, be, now);
    }

    private static boolean isValidPartner(WorldServer world, WeirPostTileEntity main) {
        if (main.other == null || !world.isBlockLoaded(main.other)) return true;
        WeirPostTileEntity other = post(world, main.other);
        return other != null && !other.master && main.getPos().equals(other.other)
            && world.getBlockState(main.other).getBlock() == RiverWeirMod.POST;
    }

    private static void tryCatch(WorldServer world, WeirPostTileEntity be, long now) {
        be.lastCatch = now;
        WeirTier tier = be.getTier();
        Item fish = Item.getByNameOrId("tfc:food/fish");
        if (fish == null) fish = Items.FISH;
        if (fish == null) return;

        float chance = Math.min(0.90f, tier.catchChance * (be.baitCharges > 0 ? 1.8f : 1.0f)
            * (1.0f - be.clog / 140.0f));
        if (world.rand.nextFloat() >= chance) {
            be.markDirty();
            return;
        }

        ItemStack catchStack = new ItemStack(fish, 1);
        int slots = Math.min(tier.storage, be.getSizeInventory());
        for (int i = 0; i < slots; i++) {
            ItemStack existing = be.getStackInSlot(i);
            if (!existing.isEmpty() && ItemStack.areItemsEqual(existing, catchStack)
                && existing.getCount() < existing.getMaxStackSize()) {
                existing.grow(1);
                onCatch(world, be, tier, now);
                return;
            }
        }
        for (int i = 0; i < slots; i++) {
            if (be.getStackInSlot(i).isEmpty()) {
                be.setInventorySlotContents(i, catchStack);
                onCatch(world, be, tier, now);
                return;
            }
        }
        be.markDirty();
    }

    private static void onCatch(WorldServer world, WeirPostTileEntity be, WeirTier tier, long now) {
        be.clog = Math.min(100, be.clog + tier.clogPerCatch);
        if (be.baitCharges > 0) be.baitCharges--;
        EnumFacing dir = direction(be.getPos(), be.other);
        if (dir != null && be.columnDepths.length > 0) {
            int col = world.rand.nextInt(be.columnDepths.length);
            int depth = world.rand.nextInt(Math.max(1, be.depthAt(col)));
            BlockPos marker = at(be.getPos(), dir, col + 1, be.netY - depth);
            be.markCatch(marker, now + 60L);
            setCatchVisual(world, marker, true);
        }
        be.markDirty();
        damage(world, be, tier.catchWear + (world.rand.nextInt(3) == 0 ? 1 : 0));
    }
}
