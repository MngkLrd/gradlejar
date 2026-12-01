package com.minemods.freshstart.registry;

import com.minemods.freshstart.FreshStart;
import com.minemods.freshstart.item.ResolutionBookItem;
import com.minemods.freshstart.item.WishStarItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, FreshStart.MOD_ID);

    public static final RegistryObject<Item> RESOLUTION_BOOK = ITEMS.register(
            "resolution_book",
            () -> new ResolutionBookItem(new Item.Properties()
                    .stacksTo(1)
                    .rarity(Rarity.UNCOMMON))
    );

    public static final RegistryObject<Item> WISH_STAR = ITEMS.register(
            "wish_star",
            () -> new WishStarItem(new Item.Properties()
                    .stacksTo(16)
                    .rarity(Rarity.RARE))
    );

    private ModItems() {
    }
}
