package dev.minemods.culinary.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class CulinaryTags {
    public static final TagKey<Item> KNIFE = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("c", "tools/knife"));

    public static boolean isKnife(ItemStack stack) {
        return !stack.isEmpty() && stack.is(KNIFE);
    }

    private CulinaryTags() {}
}
