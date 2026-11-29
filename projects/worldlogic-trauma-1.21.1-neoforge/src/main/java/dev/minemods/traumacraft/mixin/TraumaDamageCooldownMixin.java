package dev.minemods.traumacraft.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Trauma owns accepted physical injury cadence for survival players.
 * LivingIncomingDamageEvent runs after vanilla invulnerability checks, so
 * setInvulnerabilityTicks(0) cannot undo an already-running hurt window.
 * Clear only the post-hit timer before that check; vanilla immunity, armor,
 * shields and the remainder of the damage pipeline still execute normally.
 */
@Mixin(net.minecraft.world.entity.LivingEntity.class)
public abstract class TraumaDamageCooldownMixin {
    @Inject(method = "hurt", at = @At("HEAD"))
    private void traumacraft$clearPhysicalHitCooldown(DamageSource source, float amount,
            CallbackInfoReturnable<Boolean> cir) {
        if ((Object)this instanceof ServerPlayer player) dev.minemods.traumacraft.combat.PhysicalHitCooldown.clear(player, source);
    }

}
