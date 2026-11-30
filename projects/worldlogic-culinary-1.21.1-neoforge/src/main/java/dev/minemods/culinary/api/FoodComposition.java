package dev.minemods.culinary.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.minemods.culinary.api.CulinaryApi.Preparation;
import dev.minemods.culinary.api.CulinaryApi.ProductKind;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record FoodComposition(List<ItemStack> ingredients, int servings, Preparation preparation,
                              ProductKind kind, ResourceLocation recipeId) {
    private static final Codec<Preparation> PREPARATION_CODEC =
            Codec.STRING.xmap(Preparation::valueOf, Preparation::name);
    private static final Codec<ProductKind> KIND_CODEC =
            Codec.STRING.xmap(ProductKind::valueOf, ProductKind::name);
    private static final Codec<ResourceLocation> RESOURCE_CODEC =
            Codec.STRING.xmap(ResourceLocation::parse, ResourceLocation::toString);

    public static final Codec<FoodComposition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.listOf().fieldOf("ingredients").forGetter(FoodComposition::ingredients),
            Codec.intRange(1, 64).fieldOf("servings").forGetter(FoodComposition::servings),
            PREPARATION_CODEC.fieldOf("preparation").forGetter(FoodComposition::preparation),
            KIND_CODEC.fieldOf("kind").forGetter(FoodComposition::kind),
            RESOURCE_CODEC.fieldOf("recipe").forGetter(FoodComposition::recipeId)
    ).apply(instance, FoodComposition::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FoodComposition> STREAM_CODEC =
            StreamCodec.of(FoodComposition::encode, FoodComposition::decode);

    public FoodComposition {
        Objects.requireNonNull(ingredients);
        Objects.requireNonNull(preparation);
        Objects.requireNonNull(kind);
        Objects.requireNonNull(recipeId);
        if (servings < 1 || servings > 64 || ingredients.isEmpty() || ingredients.size() > 16) {
            throw new IllegalArgumentException("Invalid culinary food composition");
        }
        List<ItemStack> copy = ingredients.stream()
                .filter(stack -> stack != null && !stack.isEmpty())
                .map(ItemStack::copy)
                .toList();
        if (copy.isEmpty()) {
            throw new IllegalArgumentException("Food composition requires at least one source ingredient");
        }
        ingredients = List.copyOf(copy);
    }

    @Override
    public List<ItemStack> ingredients() {
        return ingredients.stream().map(ItemStack::copy).toList();
    }

    private static void encode(RegistryFriendlyByteBuf buffer, FoodComposition value) {
        List<ItemStack> stacks = value.ingredients();
        buffer.writeVarInt(stacks.size());
        for (ItemStack stack : stacks) {
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, stack);
        }
        buffer.writeVarInt(value.servings());
        buffer.writeUtf(value.preparation().name());
        buffer.writeUtf(value.kind().name());
        buffer.writeResourceLocation(value.recipeId());
    }

    private static FoodComposition decode(RegistryFriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 1 || count > 16) {
            throw new IllegalArgumentException("Invalid culinary ingredient count " + count);
        }
        List<ItemStack> stacks = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            stacks.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer));
        }
        return new FoodComposition(stacks, buffer.readVarInt(),
                Preparation.valueOf(buffer.readUtf(32)),
                ProductKind.valueOf(buffer.readUtf(32)),
                buffer.readResourceLocation());
    }
}
