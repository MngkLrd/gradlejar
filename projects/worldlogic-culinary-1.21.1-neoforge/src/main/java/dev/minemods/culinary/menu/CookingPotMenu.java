package dev.minemods.culinary.menu;
import dev.minemods.culinary.registry.CulinaryTags;
import dev.minemods.culinary.registry.ModMenus;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class CookingPotMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;
    public CookingPotMenu(int id, Inventory inventory) {
        this(id, inventory, new SimpleContainer(7), new SimpleContainerData(3));
    }
    public CookingPotMenu(int id, Inventory inventory, Container container, ContainerData data) {
        super(ModMenus.COOKING_POT.get(), id);
        checkContainerSize(container, 7);
        checkContainerDataCount(data, 3);
        this.container = container;
        this.data = data;
        container.startOpen(inventory.player);
        for (int row = 0; row < 2; row++) for (int column = 0; column < 3; column++) {
            int slot = row * 3 + column;
            addSlot(new IngredientSlot(container, slot, 35 + column * 18, 32 + row * 18));
        }
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++)
            addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 103 + row * 18));
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, 8 + column * 18, 161));
        addDataSlots(data);
    }
    public int waterUnits() { return data.get(0); }
    public int progress() { return data.get(1); }
    public int maxProgress() { return Math.max(1, data.get(2)); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        ItemStack empty = ItemStack.EMPTY;
        if (index < 0 || index >= slots.size()) return empty;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return empty;
        ItemStack source = slot.getItem();
        ItemStack copy = source.copy();
        if (index < 6) {
            if (!moveItemStackTo(source, 6, slots.size(), true)) return empty;
        } else if (CulinaryTags.isFoodIngredient(source) && moveItemStackTo(source, 0, 6, false)) {
            // Ingredient moved into the pot.
        } else if (index < 33) {
            if (!moveItemStackTo(source, 33, slots.size(), false)) return empty;
        } else if (!moveItemStackTo(source, 6, 33, false)) return empty;
        if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        if (source.getCount() == copy.getCount()) return empty;
        slot.onTake(player, source);
        return copy;
    }
    @Override public boolean stillValid(Player player) { return container.stillValid(player); }
    @Override public void removed(Player player) {
        super.removed(player);
        container.stopOpen(player);
    }
    private static final class IngredientSlot extends Slot {
        private IngredientSlot(Container container, int index, int x, int y) { super(container, index, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return CulinaryTags.isFoodIngredient(stack); }
    }
}
