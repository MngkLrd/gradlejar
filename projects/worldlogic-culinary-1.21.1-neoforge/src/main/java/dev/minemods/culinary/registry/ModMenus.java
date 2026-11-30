package dev.minemods.culinary.registry;
import dev.minemods.culinary.WorldLogicCulinary;
import dev.minemods.culinary.menu.CookingPotMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, WorldLogicCulinary.MOD_ID);
    public static final DeferredHolder<MenuType<?>, MenuType<CookingPotMenu>> COOKING_POT =
            MENUS.register("cooking_pot", () -> new MenuType<>(CookingPotMenu::new, FeatureFlags.DEFAULT_FLAGS));
    private ModMenus() {}
}
