package dev.minemods.culinary.registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
public final class CulinaryTags {
    public static final TagKey<Item> KNIFE = tag("c:tools/knife");
    public static final TagKey<Item> FOOD_INGREDIENTS = tag("c:foods");
    public static final TagKey<Item> VEGETABLES = tag("c:foods/vegetables");
    public static final TagKey<Item> MEATS = tag("c:foods/meat");
    public static final TagKey<Item> BASE_MEATS = tag("worldlogic_culinary:base_meats");
    public static final TagKey<Item> FISH = tag("c:foods/fish");
    public static final TagKey<Item> HERBS = tag("c:foods/herbs");
    public static final TagKey<Item> FRUITS = tag("c:foods/fruits");
    private static TagKey<Item> tag(String id) { return TagKey.create(Registries.ITEM, ResourceLocation.parse(id)); }
    public static boolean isKnife(ItemStack stack) { return !stack.isEmpty() && stack.is(KNIFE); }
    public static boolean isFoodIngredient(ItemStack stack) { return !stack.isEmpty() && stack.is(FOOD_INGREDIENTS); }
    private CulinaryTags() {}
}
