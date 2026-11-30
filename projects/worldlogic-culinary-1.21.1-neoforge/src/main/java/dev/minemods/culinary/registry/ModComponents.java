package dev.minemods.culinary.registry;

import com.mojang.serialization.Codec;
import dev.minemods.culinary.WorldLogicCulinary;
import dev.minemods.culinary.api.FoodComposition;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, WorldLogicCulinary.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<FoodComposition>> FOOD_COMPOSITION =
            COMPONENTS.registerComponentType("food_composition", builder ->
                    builder.persistent(FoodComposition.CODEC)
                            .networkSynchronized(FoodComposition.STREAM_CODEC)
                            .cacheEncoding());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemStack>> SKILLET_INGREDIENT =
            COMPONENTS.registerComponentType("skillet_ingredient", builder ->
                    builder.persistent(ItemStack.OPTIONAL_CODEC)
                            .networkSynchronized(ItemStack.OPTIONAL_STREAM_CODEC)
                            .cacheEncoding());

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SKILLET_COOKING_TIME =
            COMPONENTS.registerComponentType("skillet_cooking_time", builder ->
                    builder.persistent(Codec.INT)
                            .networkSynchronized(ByteBufCodecs.VAR_INT)
                            .cacheEncoding());

    private ModComponents() {}
}
