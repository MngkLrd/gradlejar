package dev.minemods.traumacraft.combat;

import dev.minemods.traumacraft.health.VitalityBridge;
import dev.minemods.traumacraft.integration.WorldLogicBridge;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;

/** Narrow policy for the vanilla post-hit timer; native source immunity remains untouched. */
public final class PhysicalHitCooldown {
    private PhysicalHitCooldown() {}

    public static void clear(ServerPlayer player, DamageSource source) {
        if (!WorldLogicBridge.injuryEnabled(player)
                || player.isInvulnerable()
                || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || VitalityBridge.engineFatalSource(source)) return;
        boolean physical = source.is(DamageTypeTags.IS_PROJECTILE)
                || source.is(DamageTypeTags.IS_FALL)
                || source.getEntity() != null;
        if (physical && player.invulnerableTime > 0) player.invulnerableTime = 0;
    }
}
