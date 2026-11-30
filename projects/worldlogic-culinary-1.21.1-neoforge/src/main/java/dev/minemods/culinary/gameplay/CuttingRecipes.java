package dev.minemods.culinary.gameplay;
import dev.minemods.culinary.WorldLogicCulinary;
import dev.minemods.culinary.api.CulinaryApi.CuttingResult;
import dev.minemods.culinary.registry.CulinaryTags;
import dev.minemods.culinary.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.List;
import java.util.Optional;
public final class CuttingRecipes {
    public static Optional<CuttingResult> find(ItemStack input) {
        if (input == null || input.isEmpty()) return Optional.empty();
        if (input.is(Items.COD) || input.is(Items.SALMON))
            return result(input.is(Items.COD) ? "cut_cod" : "cut_salmon", ModItems.FISH_CHUNKS.get());
        if (input.is(CulinaryTags.VEGETABLES)) return result("cut_vegetables", ModItems.CHOPPED_VEGETABLES.get());
        if (input.is(CulinaryTags.BASE_MEATS)) return result("cut_meat", ModItems.MINCED_MEAT.get());
        if (input.is(CulinaryTags.HERBS)) return result("cut_herbs", ModItems.CHOPPED_HERBS.get());
        if (input.is(CulinaryTags.FRUITS)) return result("cut_fruit", ModItems.FRUIT_PIECES.get());
        return Optional.empty();
    }
    private static Optional<CuttingResult> result(String id, net.minecraft.world.item.Item output) {
        return Optional.of(new CuttingResult(WorldLogicCulinary.id(id), List.of(new ItemStack(output)), 1));
    }
    private CuttingRecipes() {}
}
