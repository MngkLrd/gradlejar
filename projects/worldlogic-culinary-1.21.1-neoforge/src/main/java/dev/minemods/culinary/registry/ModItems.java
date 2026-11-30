package dev.minemods.culinary.registry;
import dev.minemods.culinary.WorldLogicCulinary;
import dev.minemods.culinary.item.SkilletItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, WorldLogicCulinary.MOD_ID);
    public static final Supplier<Item> CUTTING_BOARD = ITEMS.register("cutting_board",
            () -> new BlockItem(ModBlocks.CUTTING_BOARD.get(), new Item.Properties()));
    public static final Supplier<Item> STOVE = ITEMS.register("stove",
            () -> new BlockItem(ModBlocks.STOVE.get(), new Item.Properties()));
    public static final Supplier<Item> COOKING_POT = ITEMS.register("cooking_pot",
            () -> new BlockItem(ModBlocks.COOKING_POT.get(), new Item.Properties()));
    public static final Supplier<Item> SKILLET = ITEMS.register("skillet",
            () -> new SkilletItem(new Item.Properties().stacksTo(1).durability(160)));
    public static final Supplier<Item> CHOPPED_VEGETABLES = ITEMS.register("chopped_vegetables",
            () -> new Item(new Item.Properties().stacksTo(64)));
    public static final Supplier<Item> CHOPPED_HERBS = ITEMS.register("chopped_herbs",
            () -> new Item(new Item.Properties().stacksTo(64)));
    public static final Supplier<Item> FISH_CHUNKS = ITEMS.register("fish_chunks",
            () -> new Item(new Item.Properties().stacksTo(64)));
    public static final Supplier<Item> MINCED_MEAT = ITEMS.register("minced_meat",
            () -> new Item(new Item.Properties().stacksTo(64)));
    public static final Supplier<Item> FRUIT_PIECES = ITEMS.register("fruit_pieces",
            () -> new Item(new Item.Properties().stacksTo(64)));
    public static final Supplier<Item> VEGETABLE_SOUP = ITEMS.register("vegetable_soup", () -> bowlFood(5, 0.6F));
    public static final Supplier<Item> FISH_STEW = ITEMS.register("fish_stew", () -> bowlFood(6, 0.65F));
    public static final Supplier<Item> MEAT_STEW = ITEMS.register("meat_stew", () -> bowlFood(7, 0.7F));
    public static final Supplier<Item> HERBAL_BROTH = ITEMS.register("herbal_broth", () -> bowlFood(3, 0.35F));
    public static final Supplier<Item> GRILLED_FISH = ITEMS.register("grilled_fish", () -> food(5, 0.6F, 64));
    public static final Supplier<Item> GRILLED_MEAT = ITEMS.register("grilled_meat", () -> food(6, 0.65F, 64));
    public static final Supplier<Item> ROASTED_VEGETABLES = ITEMS.register("roasted_vegetables", () -> food(4, 0.5F, 64));
    private static Item bowlFood(int nutrition, float saturation) {
        FoodProperties properties = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation)
                .usingConvertsTo(Items.BOWL).build();
        return new Item(new Item.Properties().stacksTo(16).food(properties));
    }
    private static Item food(int nutrition, float saturation, int stackSize) {
        FoodProperties properties = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build();
        return new Item(new Item.Properties().stacksTo(stackSize).food(properties));
    }
    private ModItems() {}
}
