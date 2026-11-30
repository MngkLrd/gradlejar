package dev.minemods.culinary.gameplay;
import dev.minemods.culinary.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.Optional;
public final class CulinaryFoodTransforms {
    public static Optional<ItemStack> cook(ItemStack input) {
        if (input == null || input.isEmpty()) return Optional.empty();
        if (input.is(Items.COD)) return Optional.of(new ItemStack(Items.COOKED_COD));
        if (input.is(Items.SALMON)) return Optional.of(new ItemStack(Items.COOKED_SALMON));
        if (input.is(Items.BEEF)) return Optional.of(new ItemStack(Items.COOKED_BEEF));
        if (input.is(Items.PORKCHOP)) return Optional.of(new ItemStack(Items.COOKED_PORKCHOP));
        if (input.is(Items.CHICKEN)) return Optional.of(new ItemStack(Items.COOKED_CHICKEN));
        if (input.is(Items.MUTTON)) return Optional.of(new ItemStack(Items.COOKED_MUTTON));
        if (input.is(Items.RABBIT)) return Optional.of(new ItemStack(Items.COOKED_RABBIT));
        if (input.is(Items.POTATO)) return Optional.of(new ItemStack(Items.BAKED_POTATO));
        if (input.is(ModItems.FISH_CHUNKS.get())) return Optional.of(new ItemStack(ModItems.GRILLED_FISH.get()));
        if (input.is(ModItems.MINCED_MEAT.get())) return Optional.of(new ItemStack(ModItems.GRILLED_MEAT.get()));
        if (input.is(ModItems.CHOPPED_VEGETABLES.get())) return Optional.of(new ItemStack(ModItems.ROASTED_VEGETABLES.get()));
        return Optional.empty();
    }
    private CulinaryFoodTransforms() {}
}
