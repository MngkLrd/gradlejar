package dev.minemods.culinary.item;
import dev.minemods.culinary.WorldLogicCulinary;
import dev.minemods.culinary.api.CulinaryApi;
import dev.minemods.culinary.api.CulinaryApi.Preparation;
import dev.minemods.culinary.api.CulinaryApi.ProductKind;
import dev.minemods.culinary.gameplay.CulinaryFoodTransforms;
import dev.minemods.culinary.gameplay.CulinaryHeatSources;
import dev.minemods.culinary.registry.ModComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import java.util.List;
import java.util.Optional;

public final class SkilletItem extends Item {
    private static final int COOKING_TICKS = 80;
    public SkilletItem(Properties properties) { super(properties); }
    @Override public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (!CulinaryHeatSources.isHeatSource(level, context.getClickedPos())) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack skillet = context.getItemInHand();
        ItemStack stored = skillet.get(ModComponents.SKILLET_INGREDIENT.get());
        int now = (int) (level.getGameTime() % Integer.MAX_VALUE);
        if (stored == null || stored.isEmpty()) {
            ItemStack source = context.getHand() == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem();
            if (CulinaryFoodTransforms.cook(source).isEmpty()) return InteractionResult.PASS;
            ItemStack ingredient = source.copyWithCount(1);
            if (!player.getAbilities().instabuild) source.shrink(1);
            skillet.set(ModComponents.SKILLET_INGREDIENT.get(), ingredient);
            skillet.set(ModComponents.SKILLET_COOKING_TIME.get(), now);
            player.displayClientMessage(Component.translatable("message.worldlogic_culinary.skillet_started"), true);
            return InteractionResult.SUCCESS;
        }
        int started = skillet.getOrDefault(ModComponents.SKILLET_COOKING_TIME.get(), -1);
        int elapsed = started < 0 ? 0 : Math.floorMod(now - started, Integer.MAX_VALUE);
        if (elapsed < COOKING_TICKS) {
            player.displayClientMessage(Component.translatable("message.worldlogic_culinary.skillet_cooking",
                    Math.max(1, (COOKING_TICKS - elapsed + 19) / 20)), true);
            return InteractionResult.SUCCESS;
        }
        Optional<ItemStack> cooked = CulinaryFoodTransforms.cook(stored);
        if (cooked.isEmpty()) {
            skillet.remove(ModComponents.SKILLET_INGREDIENT.get());
            skillet.remove(ModComponents.SKILLET_COOKING_TIME.get());
            return InteractionResult.SUCCESS;
        }
        ItemStack output = CulinaryApi.withFoodComposition(cooked.get(), List.of(stored.copy()), 1,
                Preparation.COOKED, ProductKind.PREPARED_INGREDIENT,
                WorldLogicCulinary.id("skillet/" + BuiltInRegistries.ITEM.getKey(stored.getItem()).getPath()));
        if (!player.getInventory().add(output)) player.drop(output, false);
        skillet.remove(ModComponents.SKILLET_INGREDIENT.get());
        skillet.remove(ModComponents.SKILLET_COOKING_TIME.get());
        if (!player.getAbilities().instabuild) skillet.hurtAndBreak(1, player,
                context.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        level.playSound(null, context.getClickedPos(), SoundEvents.FURNACE_FIRE_CRACKLE,
                SoundSource.BLOCKS, 0.8F, 1.0F);
        player.displayClientMessage(Component.translatable("message.worldlogic_culinary.skillet_ready"), true);
        return InteractionResult.SUCCESS;
    }
}
