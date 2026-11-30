package dev.minemods.culinary.gameplay;
import dev.minemods.culinary.WorldLogicCulinary;
import dev.minemods.culinary.registry.ModItems;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
public final class CookingPotRecipes {
    public record Recipe(net.minecraft.resources.ResourceLocation id, List<Ingredient> ingredients,
                         ItemStack output, int cookTicks, int waterCost) {
        public Recipe {
            ingredients = List.copyOf(ingredients);
            output = output.copy();
            if (ingredients.isEmpty() || ingredients.size() > 6 || cookTicks < 20
                    || waterCost < 1 || waterCost > 3 || output.isEmpty()) throw new IllegalArgumentException("Invalid cooking-pot recipe");
        }
        @Override public ItemStack output() { return output.copy(); }
    }
    public record Match(Recipe recipe, List<Integer> slots) {
        public Match { slots = List.copyOf(slots); }
        public List<ItemStack> sourceStacks(Container inventory) {
            return slots.stream().map(slot -> inventory.getItem(slot).copyWithCount(1)).toList();
        }
        public void consume(Container inventory) {
            for (int slot : slots) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.getCount() <= 1) inventory.setItem(slot, ItemStack.EMPTY);
                else { ItemStack remainder = stack.copy(); remainder.shrink(1); inventory.setItem(slot, remainder); }
            }
        }
    }
    private static final List<Recipe> RECIPES = List.of(
            new Recipe(WorldLogicCulinary.id("vegetable_soup"),
                    List.of(Ingredient.of(ModItems.CHOPPED_VEGETABLES.get()), Ingredient.of(Items.POTATO), Ingredient.of(Items.BEETROOT)),
                    new ItemStack(ModItems.VEGETABLE_SOUP.get()), 120, 1),
            new Recipe(WorldLogicCulinary.id("fish_stew"),
                    List.of(Ingredient.of(ModItems.FISH_CHUNKS.get()), Ingredient.of(ModItems.CHOPPED_VEGETABLES.get()), Ingredient.of(Items.POTATO)),
                    new ItemStack(ModItems.FISH_STEW.get()), 140, 1),
            new Recipe(WorldLogicCulinary.id("meat_stew"),
                    List.of(Ingredient.of(ModItems.MINCED_MEAT.get()), Ingredient.of(ModItems.CHOPPED_VEGETABLES.get()), Ingredient.of(Items.POTATO)),
                    new ItemStack(ModItems.MEAT_STEW.get()), 160, 1),
            new Recipe(WorldLogicCulinary.id("herbal_broth"),
                    List.of(Ingredient.of(ModItems.CHOPPED_HERBS.get()), Ingredient.of(Items.BROWN_MUSHROOM), Ingredient.of(Items.RED_MUSHROOM)),
                    new ItemStack(ModItems.HERBAL_BROTH.get()), 100, 1)
    );
    public static List<Recipe> all() { return RECIPES; }
    public static Optional<Match> find(Container inventory) {
        for (Recipe recipe : RECIPES) {
            boolean[] used = new boolean[6];
            List<Integer> slots = new ArrayList<>(recipe.ingredients().size());
            boolean matched = true;
            for (Ingredient ingredient : recipe.ingredients()) {
                int found = -1;
                for (int slot = 0; slot < 6; slot++) {
                    ItemStack stack = inventory.getItem(slot);
                    if (!used[slot] && !stack.isEmpty() && ingredient.test(stack)) { found = slot; break; }
                }
                if (found < 0) { matched = false; break; }
                used[found] = true; slots.add(found);
            }
            if (!matched) continue;
            for (int slot = 0; slot < 6; slot++) if (!used[slot] && !inventory.getItem(slot).isEmpty()) { matched = false; break; }
            if (matched) return Optional.of(new Match(recipe, slots));
        }
        return Optional.empty();
    }
    private CookingPotRecipes() {}
}
