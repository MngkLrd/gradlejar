package dev.minemods.riverweir.blockentity;

import dev.minemods.riverweir.logic.WeirLogic;
import dev.minemods.riverweir.logic.WeirTier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ITickable;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

public final class WeirPostTileEntity extends TileEntity implements IInventory, ITickable {
    public BlockPos other;
    public boolean master;
    public int netY;
    public int wear;
    public int rollsUsed;
    public int tierId;
    public int clog;
    public int baitCharges;
    public long lastScan;
    public long lastWear;
    public long lastCatch;
    public long catchMarkerUntil;
    public BlockPos catchMarker;
    public int[] columnDepths = new int[0];
    public int[] waterKinds = new int[0];
    public int[] waterMetas = new int[0];
    private final NonNullList<ItemStack> inventory = NonNullList.withSize(27, ItemStack.EMPTY);

    public WeirTier getTier() { return WeirTier.byId(tierId); }
    public int depthAt(int column) {
        return column >= 0 && column < columnDepths.length ? columnDepths[column] : 0;
    }
    public int maxDepth() {
        int max = 0;
        for (int depth : columnDepths) max = Math.max(max, depth);
        return max;
    }
    public int waterIndex(int column, int depth) {
        int index = 0;
        for (int i = 0; i < column && i < columnDepths.length; i++) index += columnDepths[i];
        return index + depth;
    }

    public void link(BlockPos other, boolean master, int netY, int[] depths, int rolls, WeirTier tier,
                     int[] kinds, int[] metas) {
        this.other = other;
        this.master = master;
        this.netY = netY;
        this.columnDepths = depths.clone();
        this.rollsUsed = rolls;
        this.tierId = tier.id;
        this.waterKinds = kinds.clone();
        this.waterMetas = metas.clone();
        this.wear = 0;
        this.clog = 0;
        this.baitCharges = 0;
        this.lastScan = world == null ? 0 : world.getTotalWorldTime();
        this.lastWear = this.lastScan;
        this.lastCatch = this.lastScan;
        markDirty();
        if (world != null) world.notifyBlockUpdate(pos, world.getBlockState(pos), world.getBlockState(pos), 3);
    }

    public void clearLink() {
        other = null;
        master = false;
        netY = 0;
        wear = 0;
        rollsUsed = 0;
        tierId = 0;
        clog = 0;
        baitCharges = 0;
        catchMarker = null;
        catchMarkerUntil = 0;
        columnDepths = new int[0];
        waterKinds = new int[0];
        waterMetas = new int[0];
        markDirty();
        if (world != null) world.notifyBlockUpdate(pos, world.getBlockState(pos), world.getBlockState(pos), 3);
    }

    public void markCatch(BlockPos marker, long until) {
        catchMarker = marker;
        catchMarkerUntil = until;
        markDirty();
    }

    @Override public void update() {
        if (world == null || world.isRemote || !master || other == null) return;
        if (world.getTotalWorldTime() % 20L != 0L) return;
        WeirLogic.serverTick((WorldServer)world, this);
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        compound.setBoolean("HasOther", other != null);
        if (other != null) compound.setLong("Other", other.toLong());
        compound.setBoolean("Master", master);
        compound.setInteger("NetY", netY);
        compound.setInteger("Wear", wear);
        compound.setInteger("RollsUsed", rollsUsed);
        compound.setInteger("Tier", tierId);
        compound.setInteger("Clog", clog);
        compound.setInteger("BaitCharges", baitCharges);
        compound.setLong("LastScan", lastScan);
        compound.setLong("LastWear", lastWear);
        compound.setLong("LastCatch", lastCatch);
        compound.setLong("CatchMarkerUntil", catchMarkerUntil);
        compound.setBoolean("HasCatchMarker", catchMarker != null);
        if (catchMarker != null) compound.setLong("CatchMarker", catchMarker.toLong());
        compound.setIntArray("ColumnDepths", columnDepths);
        compound.setIntArray("WaterKinds", waterKinds);
        compound.setIntArray("WaterMetas", waterMetas);
        ItemStackHelper.saveAllItems(compound, inventory);
        return compound;
    }

    @Override public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        other = compound.getBoolean("HasOther") ? BlockPos.fromLong(compound.getLong("Other")) : null;
        master = compound.getBoolean("Master");
        netY = compound.getInteger("NetY");
        wear = compound.getInteger("Wear");
        rollsUsed = compound.getInteger("RollsUsed");
        tierId = compound.getInteger("Tier");
        clog = compound.getInteger("Clog");
        baitCharges = compound.getInteger("BaitCharges");
        lastScan = compound.getLong("LastScan");
        lastWear = compound.getLong("LastWear");
        lastCatch = compound.getLong("LastCatch");
        catchMarkerUntil = compound.getLong("CatchMarkerUntil");
        catchMarker = compound.getBoolean("HasCatchMarker") ? BlockPos.fromLong(compound.getLong("CatchMarker")) : null;
        columnDepths = compound.getIntArray("ColumnDepths");
        waterKinds = compound.getIntArray("WaterKinds");
        waterMetas = compound.getIntArray("WaterMetas");
        ItemStackHelper.loadAllItems(compound, inventory);
    }

    @Override public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }
    @Override public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 1, getUpdateTag()); }
    @Override public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity packet) { readFromNBT(packet.getNbtCompound()); }

    @Override public int getSizeInventory() { return inventory.size(); }
    @Override public boolean isEmpty() {
        for (ItemStack stack : inventory) if (!stack.isEmpty()) return false;
        return true;
    }
    @Override public ItemStack getStackInSlot(int index) {
        return index >= 0 && index < inventory.size() ? inventory.get(index) : ItemStack.EMPTY;
    }
    @Override public ItemStack decrStackSize(int index, int count) {
        if (index < 0 || index >= inventory.size()) return ItemStack.EMPTY;
        ItemStack result = ItemStackHelper.getAndSplit(inventory, index, count);
        if (!result.isEmpty()) markDirty();
        return result;
    }
    @Override public ItemStack removeStackFromSlot(int index) {
        if (index < 0 || index >= inventory.size()) return ItemStack.EMPTY;
        ItemStack result = ItemStackHelper.getAndRemove(inventory, index);
        if (!result.isEmpty()) markDirty();
        return result;
    }
    @Override public void setInventorySlotContents(int index, ItemStack stack) {
        if (index < 0 || index >= inventory.size()) return;
        inventory.set(index, stack == null ? ItemStack.EMPTY : stack);
        if (!inventory.get(index).isEmpty() && inventory.get(index).getCount() > getInventoryStackLimit())
            inventory.get(index).setCount(getInventoryStackLimit());
        markDirty();
    }
    @Override public int getInventoryStackLimit() { return 64; }
    @Override public boolean isUsableByPlayer(EntityPlayer player) {
        return world != null && world.getTileEntity(pos) == this && player.getDistanceSq(pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5) <= 64.0;
    }
    @Override public void openInventory(EntityPlayer player) {}
    @Override public void closeInventory(EntityPlayer player) {}
    @Override public boolean isItemValidForSlot(int index, ItemStack stack) { return false; }
    @Override public int getField(int id) {
        switch (id) { case 0: return wear; case 1: return clog; case 2: return baitCharges; default: return 0; }
    }
    @Override public void setField(int id, int value) {
        if (id == 0) wear = value; else if (id == 1) clog = value; else if (id == 2) baitCharges = value;
    }
    @Override public int getFieldCount() { return 3; }
    @Override public void clear() { inventory.clear(); markDirty(); }
    @Override public String getName() { return "container.riverweir.weir"; }
    @Override public boolean hasCustomName() { return false; }
    @Override public ITextComponent getDisplayName() { return new TextComponentTranslation(getName()); }
}
