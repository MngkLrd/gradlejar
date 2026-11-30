package dev.minemods.culinary.api;

import dev.minemods.culinary.CulinaryRecipes;
import dev.minemods.culinary.WorldLogicCulinary;
import dev.minemods.culinary.registry.ModComponents;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;
import dev.minemods.worldlogic.api.WorldLogicRecipes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class CulinaryApi {
    public static final int API_VERSION = 1;
    public static final int API_REVISION = 0;
    public static final WorldLogicCapabilities.Key<Catalog> CAPABILITY =
            new WorldLogicCapabilities.Key<>(ResourceLocation.fromNamespaceAndPath("worldlogic", "culinary_processing"), API_VERSION, Catalog.class);

    private static final Logger LOGGER = LoggerFactory.getLogger("WorldLogicCulinary");
    private static final Map<ResourceLocation, CuttingProvider> PROVIDERS = new ConcurrentHashMap<>();
    private static final Set<ResourceLocation> WARNED = ConcurrentHashMap.newKeySet();
    private static final Catalog CATALOG = new CatalogImpl();

    public enum Preparation { RAW, COOKED }
    public enum ProductKind { PREPARED_INGREDIENT, MEAL }

    public interface Catalog {
        Optional<FoodProduct> foodProduct(ItemStack stack);
        Optional<CuttingResult> previewCut(ItemStack input, ItemStack knife);
        List<WorldLogicRecipes.ProcessingRecipe> processingRecipes();
    }

    @FunctionalInterface
    public interface CuttingProvider {
        Optional<CuttingResult> preview(ItemStack input, ItemStack knife);
    }

    public record FoodProduct(ResourceLocation productId, ProductKind category, List<ItemStack> ingredients,
                              int servings, Preparation preparation, ResourceLocation recipeId) {
        public FoodProduct {
            Objects.requireNonNull(productId);
            Objects.requireNonNull(category);
            Objects.requireNonNull(ingredients);
            Objects.requireNonNull(preparation);
            Objects.requireNonNull(recipeId);
            if (servings < 1 || servings > 64) throw new IllegalArgumentException("Invalid servings");
            ingredients = ingredients.stream().filter(s -> s != null && !s.isEmpty()).map(ItemStack::copy).toList();
            if (ingredients.isEmpty() || ingredients.size() > 16) throw new IllegalArgumentException("Invalid ingredients");
        }
        @Override public List<ItemStack> ingredients() {
            return ingredients.stream().map(ItemStack::copy).toList();
        }
    }

    public record CuttingResult(ResourceLocation recipeId, List<ItemStack> outputs, int toolDamage,
                                boolean preserveOutputMetadata) {
        public CuttingResult(ResourceLocation recipeId, List<ItemStack> outputs, int toolDamage) {
            this(recipeId, outputs, toolDamage, false);
        }
        public CuttingResult {
            Objects.requireNonNull(recipeId);
            Objects.requireNonNull(outputs);
            outputs = outputs.stream().filter(s -> s != null && !s.isEmpty()).map(ItemStack::copy).toList();
            if (outputs.isEmpty() || outputs.size() > 16 || toolDamage < 1 || toolDamage > 64) {
                throw new IllegalArgumentException("Invalid cutting result");
            }
        }
        @Override public List<ItemStack> outputs() {
            return outputs.stream().map(ItemStack::copy).toList();
        }
    }

    public static Catalog catalog() { return CATALOG; }

    public static boolean registerCuttingProvider(ResourceLocation providerId, CuttingProvider provider) {
        Objects.requireNonNull(providerId);
        Objects.requireNonNull(provider);
        return PROVIDERS.putIfAbsent(providerId, provider) == null;
    }

    public static Optional<FoodProduct> foodProduct(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return Optional.empty();
        FoodComposition composition = stack.get(ModComponents.FOOD_COMPOSITION.get());
        if (composition == null) return Optional.empty();
        return Optional.of(new FoodProduct(BuiltInRegistries.ITEM.getKey(stack.getItem()), composition.kind(),
                composition.ingredients(), composition.servings(), composition.preparation(), composition.recipeId()));
    }

    public static ItemStack withFoodComposition(ItemStack output, List<ItemStack> sourceIngredients, int servings,
                                                Preparation preparation, ProductKind kind, ResourceLocation recipeId) {
        if (output == null || output.isEmpty()) return ItemStack.EMPTY;
        ItemStack result = output.copy();
        result.set(ModComponents.FOOD_COMPOSITION.get(),
                new FoodComposition(sourceIngredients, servings, preparation, kind, recipeId));
        return result;
    }

    public static Optional<CuttingResult> previewCut(ItemStack input, ItemStack knife) {
        if (input == null || input.isEmpty() || knife == null || knife.isEmpty()) return Optional.empty();
        for (Map.Entry<ResourceLocation, CuttingProvider> entry : PROVIDERS.entrySet().stream()
                .sorted(Map.Entry.comparingByKey()).toList()) {
            try {
                Optional<CuttingResult> result = entry.getValue().preview(input.copy(), knife.copy());
                if (result != null && result.isPresent()) {
                    CuttingResult value = result.get();
                    return Optional.of(new CuttingResult(value.recipeId(), value.outputs(),
                            value.toolDamage(), value.preserveOutputMetadata()));
                }
            } catch (RuntimeException | LinkageError failure) {
                if (WARNED.add(entry.getKey())) {
                    LOGGER.warn("Culinary cutting provider {} failed; optional integration isolated", entry.getKey(), failure);
                }
            }
        }
        return Optional.empty();
    }

    private static final class CatalogImpl implements Catalog {
        @Override public Optional<FoodProduct> foodProduct(ItemStack stack) { return CulinaryApi.foodProduct(stack); }
        @Override public Optional<CuttingResult> previewCut(ItemStack input, ItemStack knife) { return CulinaryApi.previewCut(input, knife); }
        @Override public List<WorldLogicRecipes.ProcessingRecipe> processingRecipes() { return CulinaryRecipes.processing(); }
    }

    private CulinaryApi() {}
}
