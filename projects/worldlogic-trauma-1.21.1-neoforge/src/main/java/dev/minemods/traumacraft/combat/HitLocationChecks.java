package dev.minemods.traumacraft.combat;

import com.mojang.authlib.GameProfile;
import dev.minemods.traumacraft.health.BodyPart;
import dev.minemods.traumacraft.health.BodyState;
import dev.minemods.traumacraft.health.BodyStates;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Dedicated-server regression for bilateral routing and the real incoming-damage pipeline. */
public final class HitLocationChecks {
    private HitLocationChecks() {}

    private static void check(boolean ok, String detail) {
        if (!ok) throw new IllegalStateException("Hit location QA: " + detail);
    }

    /** NeoForge's stock FakePlayer is intentionally invulnerable; this fixture changes only that rule. */
    private static final class DamageableFakePlayer extends FakePlayer {
        DamageableFakePlayer(ServerLevel level) {
            super(level, new GameProfile(
                    UUID.nameUUIDFromBytes("trauma-hit-location-qa".getBytes(StandardCharsets.UTF_8)),
                    "TraumaHitQA"));
        }
        @Override public boolean isInvulnerableTo(DamageSource source) { return false; }
    }

    private static Vec3 sidePoint(DamageableFakePlayer player, float yaw, double height, double lateral) {
        double radians = Math.toRadians(yaw);
        double forwardX = -Math.sin(radians);
        double forwardZ = Math.cos(radians);
        double leftX = forwardZ;
        double leftZ = -forwardX;
        AABB box = player.getBoundingBox();
        return new Vec3(player.getX() + leftX * lateral,
                box.minY + box.getYsize() * height,
                player.getZ() + leftZ * lateral);
    }

    private static void arrowHit(DamageableFakePlayer player, ServerLevel level, Skeleton shooter,
                                 Vec3 point, BodyPart expected, String label) {
        BodyState body = BodyStates.get(player);
        float before = body.health(expected);
        Arrow arrow = new Arrow(EntityType.ARROW, level);
        arrow.setOwner(shooter);
        arrow.setBaseDamage(2.0);
        arrow.setDeltaMovement(new Vec3(0, 0, 1));
        // The projectile must be a live level entity, as it is during an actual skeleton shot.
        arrow.setPos(player.getX() - 1.5, point.y, player.getZ());
        arrow.setDeltaMovement(new Vec3(1, 0, 0));
        check(level.addFreshEntity(arrow), label + ": arrow fixture could not enter the server level");
        var hit = new EntityHitResult(player, point);
        NeoForge.EVENT_BUS.post(new ProjectileImpactEvent(arrow, hit));
        var source = player.damageSources().arrow(arrow, shooter);
        player.invulnerableTime = 20;
        dev.minemods.traumacraft.mixin.TraumaDamageCooldownMixin.clearPhysicalCooldown(player, source);
        check(player.invulnerableTime == 0, label + ": active physical hurt window was not cleared before vanilla checks");
        var container = new DamageContainer(source, 2.0F);
        NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(player, container));
        // Mirrors hurtServer: install the post-hit window before the Pre damage event.
        player.invulnerableTime = container.getPostAttackInvulnerabilityTicks();
        var pre = new LivingDamageEvent.Pre(player, container);
        NeoForge.EVENT_BUS.post(pre);
        check(pre.getNewDamage() > 0 && pre.getNewDamage() <= .0011F,
                label + ": Trauma must leave a positive accepted backing pulse");
        check(container.getPostAttackInvulnerabilityTicks() == 0,
                label + ": Trauma did not remove the vanilla post-attack cooldown");
        NeoForge.EVENT_BUS.post(new LivingDamageEvent.Post(player, container));
        // Production flushes at EntityTickEvent.Post; advance that boundary in the fixture.
        dev.minemods.traumacraft.event.TraumaEvents.flushBackingHealth(player);
        check(body.health(expected) < before, label + ": projectile contact was not routed to " + expected);
        check(player.invulnerableTime == 0, label + ": post-attack invulnerability was not set to zero");
        check(player.getHealth() == player.getMaxHealth() && player.getAbsorptionAmount() == 0,
                label + ": vanilla backing pools were not restored");
        arrow.discard();
    }

    public static void verify(net.minecraft.server.level.ServerPlayer fixture) {
        ServerLevel level = fixture.serverLevel();
        DamageableFakePlayer player = new DamageableFakePlayer(level);
        player.setPos(fixture.getX(), fixture.getY(), fixture.getZ());
        level.addNewPlayer(player);
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.getAbilities().invulnerable = false;
        player.getAbilities().mayBuild = true;
        BodyState body = BodyStates.get(player);
        Skeleton shooter = EntityType.SKELETON.create(level);
        check(shooter != null, "skeleton fixture creation");
        shooter.setNoAi(true);
        check(level.addFreshEntity(shooter), "skeleton fixture could not enter the server level");
        try {
            body.reset();
            player.setXRot(0);
            for (float yaw : new float[]{0, 90, 180, 270}) {
                player.setYRot(yaw);
                player.yBodyRot = yaw;
                player.yHeadRot = yaw;
                check(HitLocation.classify(player, sidePoint(player, yaw, .70, .22)) == BodyPart.LEFT_ARM,
                        "left arm at body yaw " + yaw);
                check(HitLocation.classify(player, sidePoint(player, yaw, .70, -.22)) == BodyPart.RIGHT_ARM,
                        "right arm at body yaw " + yaw);
                check(HitLocation.classify(player, sidePoint(player, yaw, .22, .22)) == BodyPart.LEFT_LEG,
                        "left leg at body yaw " + yaw);
                check(HitLocation.classify(player, sidePoint(player, yaw, .22, -.22)) == BodyPart.RIGHT_LEG,
                        "right leg at body yaw " + yaw);
                check(HitLocation.classify(player, sidePoint(player, yaw, .22, 0)) == BodyPart.STOMACH,
                        "lower centerline must not default to right leg at yaw " + yaw);
                check(HitLocation.classify(player, sidePoint(player, yaw, .70, 0)) == BodyPart.CHEST,
                        "upper centerline must not default to right arm at yaw " + yaw);
            }
            player.setYRot(180);
            player.yHeadRot = 180;
            player.yBodyRot = 0;
            check(HitLocation.classify(player, sidePoint(player, 0, .70, .22)) == BodyPart.LEFT_ARM,
                    "head/camera yaw must not mirror body-side classification");

            player.setYRot(0);
            player.yBodyRot = 0;
            player.yHeadRot = 0;
            shooter.setPos(player.getX() + 2, player.getY(), player.getZ());
            shooter.setYRot(90);
            shooter.yBodyRot = 90;
            shooter.yHeadRot = 90;
            shooter.setXRot(10);
            check(HitLocation.impact(player, player.damageSources().mobAttack(shooter)).region() == BodyPart.LEFT_ARM,
                    "melee approach from the victim's left");
            shooter.setPos(player.getX() - 2, player.getY(), player.getZ());
            shooter.setYRot(270);
            shooter.yBodyRot = 270;
            shooter.yHeadRot = 270;
            check(HitLocation.impact(player, player.damageSources().mobAttack(shooter)).region() == BodyPart.RIGHT_ARM,
                    "melee approach from the victim's right");

            for (float yaw : new float[]{0, 90, 180, 270}) {
                body.reset();
                player.setYRot(yaw);
                player.yBodyRot = yaw;
                player.yHeadRot = yaw;
                arrowHit(player, level, shooter, sidePoint(player, yaw, .70, .22),
                        BodyPart.LEFT_ARM, "captured left-arm arrow at body yaw " + yaw);
            }
            body.reset();
            player.setYRot(0);
            player.yBodyRot = 0;
            player.yHeadRot = 0;
            player.invulnerableTime = 0;
            arrowHit(player, level, shooter, sidePoint(player, 0, .70, .22), BodyPart.LEFT_ARM, "left arm");
            check(body.health(BodyPart.LEFT_ARM) < BodyPart.LEFT_ARM.maximum
                    && body.health(BodyPart.RIGHT_ARM) == BodyPart.RIGHT_ARM.maximum, "actual left-arm arrow damage");
            arrowHit(player, level, shooter, sidePoint(player, 0, .70, -.22), BodyPart.RIGHT_ARM, "right arm");
            check(body.health(BodyPart.RIGHT_ARM) < BodyPart.RIGHT_ARM.maximum, "actual right-arm arrow damage");
            arrowHit(player, level, shooter, sidePoint(player, 0, .22, .22), BodyPart.LEFT_LEG, "left leg");
            check(body.health(BodyPart.LEFT_LEG) < BodyPart.LEFT_LEG.maximum, "actual left-leg arrow damage");
            arrowHit(player, level, shooter, sidePoint(player, 0, .22, -.22), BodyPart.RIGHT_LEG, "right leg");
            check(body.health(BodyPart.RIGHT_LEG) < BodyPart.RIGHT_LEG.maximum, "actual right-leg arrow damage");

            float rightLegAfterSideHit = body.health(BodyPart.RIGHT_LEG);
            arrowHit(player, level, shooter, sidePoint(player, 0, .22, 0), BodyPart.STOMACH, "centerline");
            check(body.health(BodyPart.STOMACH) < BodyPart.STOMACH.maximum
                    && body.health(BodyPart.RIGHT_LEG) == rightLegAfterSideHit,
                    "centerline projectile damages torso, not right leg");
            check(player.getHealth() == player.getMaxHealth() && player.getAbsorptionAmount() == 0,
                    "accepted arrow must not drain vanilla health or absorption");
            body.reset();
            TraumaEvents.applyDamage(player, body, player.damageSources().fall(), 5);
            check(body.health(BodyPart.LEFT_LEG) < BodyPart.LEFT_LEG.maximum
                    && body.health(BodyPart.RIGHT_LEG) < BodyPart.RIGHT_LEG.maximum,
                    "fall impact damages both legs symmetrically");
            check(body.health(BodyPart.LEFT_ARM) == BodyPart.LEFT_ARM.maximum
                    && body.health(BodyPart.RIGHT_ARM) == BodyPart.RIGHT_ARM.maximum,
                    "fall impact does not misroute into arms");
        } finally {
            HitLocation.clearContacts();
            shooter.discard();
            body.reset();
            BodyStates.flush(player);
            BodyStates.forget(player);
            level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
        }
    }
}
