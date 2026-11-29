package dev.minemods.traumacraft.combat;

import dev.minemods.traumacraft.health.BodyPart;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Resolves anatomical zones from the actual impact point and the victim's body orientation. */
public final class HitLocation {
    private static final double LEG_SIDE_THRESHOLD = 0.28;
    private static final double ARM_SIDE_THRESHOLD = 0.38;
    private record Contact(UUID victim, Vec3 point, long gameTime) {}

    // ProjectileImpactEvent is posted immediately before vanilla processes EntityHitResult.
    // Weak keys avoid retaining arrows that were canceled, discarded or never damaged a player.
    private static final Map<Projectile, Contact> PROJECTILE_CONTACTS = new WeakHashMap<>();

    private HitLocation() {}

    public record Impact(BodyPart region, double lateral, double height, boolean rear) {}

    public static BodyPart locate(Player victim, DamageSource source) {
        return impact(victim, source).region();
    }

    /** Capture the exact ray/entity intersection before AbstractArrow applies damage. */
    public static void capture(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof ServerPlayer player)
                || !(event.getProjectile().level() instanceof ServerLevel level)) return;

        long now = level.getGameTime();
        PROJECTILE_CONTACTS.entrySet().removeIf(entry -> entry.getValue().gameTime() != now);
        PROJECTILE_CONTACTS.put(event.getProjectile(),
                new Contact(player.getUUID(), hit.getLocation(), now));
    }

    public static void clearContacts() {
        PROJECTILE_CONTACTS.clear();
    }

    public static Impact impact(Player victim, DamageSource source) {
        Entity direct = source.getDirectEntity();
        Entity attacker = source.getEntity();
        AABB box = victim.getBoundingBox();

        Vec3 hit = consumeProjectileContact(victim, direct);
        if (hit == null && direct != null && direct != attacker) {
            // Fallback for projectiles from mods that do not post ProjectileImpactEvent.
            hit = direct.getBoundingBox().getCenter();
        } else if (hit == null && attacker != null) {
            hit = meleeContact(box, attacker);
        } else if (hit == null) {
            hit = source.getSourcePosition();
            if (hit == null) hit = box.getCenter();
        }

        hit = clamp(box, hit);
        double h = Math.max(0, Math.min(1, (hit.y - box.minY) / Math.max(.01, box.getYsize())));
        double side = Math.max(-1, Math.min(1,
                lateral(victim, hit) / Math.max(.01, box.getXsize() / 2)));

        // Rear/front is relative to the torso, not the independently moving camera/head.
        Vec3 origin = attacker != null ? attacker.getBoundingBox().getCenter() : source.getSourcePosition();
        Vec3 forward = bodyForward(victim);
        Vec3 center = box.getCenter();
        boolean rear = origin != null
                && (origin.x - center.x) * forward.x + (origin.z - center.z) * forward.z < 0;

        return new Impact(classify(victim, hit), side, h, rear);
    }

    private static Vec3 consumeProjectileContact(Player victim, Entity direct) {
        if (!(direct instanceof Projectile projectile)) return null;
        Contact contact = PROJECTILE_CONTACTS.remove(projectile);
        if (contact == null || !contact.victim().equals(victim.getUUID())
                || contact.gameTime() != victim.level().getGameTime()) return null;
        return contact.point();
    }

    private static Vec3 meleeContact(AABB box, Entity attacker) {
        Vec3 start = attacker.getEyePosition();
        Vec3 end = start.add(attacker.getLookAngle().scale(6.0));
        var ray = box.inflate(.04).clip(start, end);
        if (ray.isPresent()) return clamp(box, ray.get());

        // A stale or slightly misaligned mob look ray must not collapse every hit to body center.
        Vec3 attackerCenter = attacker.getBoundingBox().getCenter();
        var approach = box.clip(attackerCenter, box.getCenter());
        return clamp(box, approach.orElse(attackerCenter));
    }

    static BodyPart classify(Player victim, Vec3 hit) {
        AABB box = victim.getBoundingBox();
        double y = Math.max(0, Math.min(1, (hit.y - box.minY) / Math.max(.01, box.getYsize())));
        double side = lateral(victim, hit) / Math.max(.01, box.getXsize() / 2);

        if (y >= 0.84) return BodyPart.HEAD;

        // A centerline impact is torso damage, never an arbitrary right-side limb hit.
        if (y < 0.43 && Math.abs(side) >= LEG_SIDE_THRESHOLD) {
            return side > 0 ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
        }
        if (y < 0.55) return BodyPart.STOMACH;

        if (y > 0.58 && Math.abs(side) >= ARM_SIDE_THRESHOLD) {
            return side > 0 ? BodyPart.LEFT_ARM : BodyPart.RIGHT_ARM;
        }
        return BodyPart.CHEST;
    }

    /** Minecraft body yaw: positive lateral displacement is the victim's anatomical left. */
    private static Vec3 bodyForward(Player victim) {
        double yaw = Math.toRadians(victim.yBodyRot);
        return new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
    }

    private static double lateral(Player victim, Vec3 hit) {
        Vec3 forward = bodyForward(victim);
        return (hit.x - victim.getX()) * forward.z - (hit.z - victim.getZ()) * forward.x;
    }

    private static Vec3 clamp(AABB box, Vec3 point) {
        return new Vec3(
                Math.max(box.minX, Math.min(box.maxX, point.x)),
                Math.max(box.minY, Math.min(box.maxY, point.y)),
                Math.max(box.minZ, Math.min(box.maxZ, point.z)));
    }
}
