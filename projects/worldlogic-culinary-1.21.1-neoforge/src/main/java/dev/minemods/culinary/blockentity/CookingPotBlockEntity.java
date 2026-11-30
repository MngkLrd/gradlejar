package dev.minemods.culinary.blockentity;
import dev.minemods.culinary.api.CulinaryApi;
import dev.minemods.culinary.api.CulinaryApi.Preparation;
import dev.minemods.culinary.api.CulinaryApi.ProductKind;
import dev.minemods.culinary.gameplay.CookingPotRecipes;
import dev.minemods.culinary.gameplay.CulinaryHeatSources;
import dev.minemods.culinary.menu.CookingPotMenu;
import dev.minemods.culinary.registry.CulinaryTags;
import dev.minemods.culinary.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.util.Objects;
import java.util.Optional;

public final class CookingPotBlockEntity extends BlockEntity implements Container, MenuProvider {
    public static final int INGREDIENT_SLOTS = 6;
    public static final int OUTPUT_SLOT = 6;
    public static final int MAX_WATER = 3;
    public static final int MAX_PROGRESS = 160;
    private final NonNullList<ItemStack> items = NonNullList.withSize(7, ItemStack.EMPTY);
    private int waterUnits;
    private int cookingProgress;
    private ResourceLocation activeRecipe;
    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) { case 0 -> waterUnits; case 1 -> cookingProgress; case 2 -> MAX_PROGRESS; default -> 0; };
        }
        @Override public void set(int index, int value) {
            if (index == 0) waterUnits = Math.max(0, Math.min(MAX_WATER, value));
            if (index == 1) cookingProgress = Math.max(0, Math.min(MAX_PROGRESS, value));
        }
        @Override public int getCount() { return 3; }
    };
    public CookingPotBlockEntity(BlockPos pos, BlockState state) { super(ModBlockEntities.COOKING_POT.get(), pos, state); }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CookingPotBlockEntity pot) {
        if (level.isClientSide) return;
        Optional<CookingPotRecipes.Match> found = CookingPotRecipes.find(pot);
        if (found.isEmpty() || pot.waterUnits <= 0 || !CulinaryHeatSources.isHeatSource(level, pos.below())) {
            pot.resetProgress();
            return;
        }
        CookingPotRecipes.Match match = found.get();
        CookingPotRecipes.Recipe recipe = match.recipe();
        if (pot.waterUnits < recipe.waterCost()) { pot.resetProgress(); return; }
        ItemStack prepared = CulinaryApi.withFoodComposition(recipe.output(), match.sourceStacks(pot), 1,
                Preparation.COOKED, ProductKind.MEAL, recipe.id());
        ItemStack output = pot.items.get(OUTPUT_SLOT);
        if (!output.isEmpty() && (!ItemStack.isSameItemSameComponents(output, prepared)
                || output.getCount() >= output.getMaxStackSize())) { pot.resetProgress(); return; }
        if (!Objects.equals(pot.activeRecipe, recipe.id())) {
            pot.activeRecipe = recipe.id();
            pot.cookingProgress = 0;
        }
        pot.cookingProgress++;
        if (pot.cookingProgress >= recipe.cookTicks()) {
            if (output.isEmpty()) pot.items.set(OUTPUT_SLOT, prepared);
            else output.grow(prepared.getCount());
            match.consume(pot);
            pot.waterUnits -= recipe.waterCost();
            pot.cookingProgress = 0;
            pot.activeRecipe = null;
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.BREWING_STAND_BREW,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.95F);
            pot.setChanged();
        } else if (pot.cookingProgress % 10 == 0) pot.setChanged();
    }
    private void resetProgress() {
        if (cookingProgress != 0 || activeRecipe != null) {
            cookingProgress = 0;
            activeRecipe = null;
            setChanged();
        }
    }
    public boolean addWater(int amount) {
        if (amount < 1 || waterUnits + amount > MAX_WATER) return false;
        waterUnits += amount;
        setChanged();
        return true;
    }
    public boolean addIngredient(ItemStack held) {
        if (!CulinaryTags.isFoodIngredient(held)) return false;
        for (int slot = 0; slot < INGREDIENT_SLOTS; slot++) if (items.get(slot).isEmpty()) {
            items.set(slot, held.copyWithCount(1));
            setChanged();
            return true;
        }
        return false;
    }
    public boolean hasMeal() { return !items.get(OUTPUT_SLOT).isEmpty(); }
    public ItemStack takeMeal() {
        ItemStack meal = ContainerHelper.removeItem(items, OUTPUT_SLOT, 1);
        if (!meal.isEmpty()) setChanged();
        return meal;
    }
    public int waterUnits() { return waterUnits; }
    public int cookingProgress() { return cookingProgress; }
    public int maxProgress() { return MAX_PROGRESS; }
    public ContainerData containerData() { return data; }
    @Override public Component getDisplayName() { return Component.translatable("container.worldlogic_culinary.cooking_pot"); }
    @Override public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new CookingPotMenu(id, inventory, this, data);
    }
    @Override public int getContainerSize() { return items.size(); }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return slot >= 0 && slot < items.size() ? items.get(slot) : ItemStack.EMPTY; }
    @Override public ItemStack removeItem(int slot, int amount) {
        if (slot < 0 || slot >= items.size() || amount <= 0) return ItemStack.EMPTY;
        ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
        if (!removed.isEmpty()) setChanged();
        return removed;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        return slot >= 0 && slot < items.size() ? ContainerHelper.takeItem(items, slot) : ItemStack.EMPTY;
    }
    @Override public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= INGREDIENT_SLOTS || (!stack.isEmpty() && !canPlaceItem(slot, stack))) return;
        items.set(slot, stack.copy());
        setChanged();
    }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot >= 0 && slot < INGREDIENT_SLOTS && CulinaryTags.isFoodIngredient(stack);
    }
    @Override public boolean stillValid(Player player) {
        return level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                worldPosition.getZ() + 0.5) <= 64.0;
    }
    @Override public void clearContent() {
        for (int i = 0; i < items.size(); i++) items.set(i, ItemStack.EMPTY);
        waterUnits = 0; cookingProgress = 0; activeRecipe = null; setChanged();
    }
    @Override public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("WaterUnits", waterUnits);
        tag.putInt("CookingProgress", cookingProgress);
        if (activeRecipe != null) tag.putString("ActiveRecipe", activeRecipe.toString());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
        waterUnits = Math.max(0, Math.min(MAX_WATER, tag.getInt("WaterUnits")));
        cookingProgress = Math.max(0, Math.min(MAX_PROGRESS, tag.getInt("CookingProgress")));
        activeRecipe = tag.contains("ActiveRecipe") ? ResourceLocation.tryParse(tag.getString("ActiveRecipe")) : null;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) { loadAdditional(tag, registries); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
