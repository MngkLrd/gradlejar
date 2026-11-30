package dev.minemods.riverweir.menu;

import dev.minemods.riverweir.blockentity.WeirPostTileEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ICrafting;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

public final class ContainerWeir extends Container {
    private final WeirPostTileEntity tile;
    private final int netSlots;
    private final int rows;
    private final int upperHeight;
    private final int playerTop;
    private final int playerInventoryY;
    private final int hotbarY;
    private final int imageHeight;
    private final List<ICrafting> weirListeners = new ArrayList<ICrafting>();
    private int clientWear;
    private int clientClog;
    private int clientBait;

    public ContainerWeir(InventoryPlayer playerInventory, WeirPostTileEntity tile) {
        this.tile = tile;
        this.netSlots = Math.max(2, Math.min(27, tile.getTier().storage));
        this.rows = (netSlots + 8) / 9;
        this.upperHeight = 17 + rows * 18;
        this.playerTop = upperHeight + 18;
        this.playerInventoryY = playerTop + 14;
        this.hotbarY = playerTop + 72;
        this.imageHeight = playerTop + 96;

        for (int i = 0; i < netSlots; i++) {
            int x = netSlots == 2 ? 70 + i * 18 : 8 + (i % 9) * 18;
            int y = netSlots == 2 ? 17 : 17 + (i / 9) * 18;
            addSlotToContainer(new Slot(tile, i, x, y) {
                @Override public boolean isItemValid(ItemStack stack) { return false; }
            });
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlotToContainer(new Slot(playerInventory, col + row * 9 + 9,
                    8 + col * 18, playerInventoryY + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlotToContainer(new Slot(playerInventory, col, 8 + col * 18, hotbarY));
        }
    }

    public int getNetSlots() { return netSlots; }
    public int getRows() { return rows; }
    public int getUpperHeight() { return upperHeight; }
    public int getPlayerTop() { return playerTop; }
    public int getImageHeight() { return imageHeight; }
    public int getWear() { return clientWear; }
    private int wearPercent() { return tile.getTier().endurance <= 0 ? 0 : Math.max(0, 100 - (tile.wear * 100 / tile.getTier().endurance)); }
    public int getClog() { return clientClog; }
    public int getBait() { return clientBait; }

    @Override public void addListener(ICrafting listener) {
        super.addListener(listener);
        weirListeners.add(listener);
        listener.sendProgressBarUpdate(this, 0, wearPercent());
        listener.sendProgressBarUpdate(this, 1, tile.clog);
        listener.sendProgressBarUpdate(this, 2, tile.baitCharges);
    }

    @Override public void detectAndSendChanges() {
        super.detectAndSendChanges();
        for (ICrafting listener : weirListeners) {
            listener.sendProgressBarUpdate(this, 0, wearPercent());
            listener.sendProgressBarUpdate(this, 1, tile.clog);
            listener.sendProgressBarUpdate(this, 2, tile.baitCharges);
        }
    }

    @Override public void updateProgressBar(int id, int data) {
        if (id == 0) clientWear = data;
        else if (id == 1) clientClog = data;
        else if (id == 2) clientBait = data;
    }

    @Override public boolean canInteractWith(EntityPlayer player) {
        return tile != null && tile.isUsableByPlayer(player);
    }

    @Override public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        if (index < 0 || index >= netSlots) return ItemStack.EMPTY;
        Slot slot = inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) return ItemStack.EMPTY;
        ItemStack stack = slot.getStack();
        ItemStack original = stack.copy();
        if (!mergeItemStack(stack, netSlots, inventorySlots.size(), true)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.putStack(ItemStack.EMPTY);
        else slot.onSlotChanged();
        slot.onTake(player, stack);
        return original;
    }
}
