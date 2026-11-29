package dev.minemods.traumacraft.mixin;

import dev.minemods.traumacraft.integration.WorldLogicBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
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
@Mixin(LivingEntity.class)
public abstract class TraumaDamageCooldownMixin {
    @Shadow public int invulnerableTime;

    @Inject(method = "hurt", at = @At("HEAD"))
    private void traumacraft$clearPhysicalHitCooldown(DamageSource source, float amount,
            CallbackInfoReturnable<Boolean> cir) {
        if ((Object)this instanceof ServerPlayer player) clearPhysicalCooldown(player, source);
    }

    /** Shared policy entry point, also exercised by the server regression suite. */
    public static void clearPhysicalCooldown(ServerPlayer player, DamageSource source) {
        if (!WorldLogicBridge.injuryEnabled(player)
                || player.isInvulnerable()
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || dev.minemods.traumacraft.health.VitalityBridge.engineFatalSource(source)) return;
        boolean physical = source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(DamageTypeTags.IS_FALL)
                || source.getEntity() != null;
        if (physical && ((LivingEntity)(Object)player).invulnerableTime > 0)
            ((LivingEntity)(Object)player).invulnerableTime = 0;
    }
}
