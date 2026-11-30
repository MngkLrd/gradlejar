package dev.minemods.culinary.registry;
import dev.minemods.culinary.WorldLogicCulinary;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, WorldLogicCulinary.MOD_ID);
    public static final Supplier<CreativeModeTab> CULINARY = TABS.register("culinary", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.worldlogic_culinary.culinary"))
                    .icon(() -> new ItemStack(ModItems.COOKING_POT.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.CUTTING_BOARD.get());
                        output.accept(ModItems.STOVE.get());
                        output.accept(ModItems.COOKING_POT.get());
                        output.accept(ModItems.SKILLET.get());
                        output.accept(ModItems.CHOPPED_VEGETABLES.get());
                        output.accept(ModItems.CHOPPED_HERBS.get());
                        output.accept(ModItems.FISH_CHUNKS.get());
                        output.accept(ModItems.MINCED_MEAT.get());
                        output.accept(ModItems.FRUIT_PIECES.get());
                        output.accept(ModItems.VEGETABLE_SOUP.get());
                        output.accept(ModItems.FISH_STEW.get());
                        output.accept(ModItems.MEAT_STEW.get());
                        output.accept(ModItems.HERBAL_BROTH.get());
                        output.accept(ModItems.GRILLED_FISH.get());
                        output.accept(ModItems.GRILLED_MEAT.get());
                        output.accept(ModItems.ROASTED_VEGETABLES.get());
                    }).build());
    private ModCreativeTabs() {}
}
