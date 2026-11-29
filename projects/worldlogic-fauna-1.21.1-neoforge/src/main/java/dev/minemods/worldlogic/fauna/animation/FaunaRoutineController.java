package dev.minemods.worldlogic.fauna.animation;

import dev.minemods.worldlogic.api.WorldLogicFauna;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import dev.minemods.worldlogic.fauna.entity.WildSpeciesEntity;
import dev.minemods.worldlogic.fauna.integration.CoreFaunaBridge;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.UUID;

/**
 * Maps Core-owned ecology modes to Fauna's species-authored clips.
 * Core remains the only animation runtime: it owns clip registration, priority,
 * playback time, blending and network synchronization. This class has no clock.
 */
public final class FaunaRoutineController {
    private record Active(ResourceLocation clip, UUID token) {}
    private static final Map<WildSpeciesEntity, Active> ACTIVE = new WeakHashMap<>();

    private FaunaRoutineController() {}

    public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof WildSpeciesEntity animal)
            || animal.level().isClientSide || !animal.isAlive()) return;
        if (Math.floorMod(animal.tickCount + animal.getId(), 5) != 0) return;

        var api = FaunaAnimationBridge.contract();
        var playback = api.playback(animal).orElse(null);
        var active = ACTIVE.get(animal);
        if (active != null && (playback == null || !active.token().equals(playback.token()))) {
            ACTIVE.remove(animal);
            active = null;
        }

        var desired = desired(animal);
        if (desired == null) {
            if (active != null) api.stop(animal, active.token());
            ACTIVE.remove(animal);
            return;
        }

        var clipId = FaunaAnimationBridge.routineId(animal.profile().path(), desired);
        if (playback != null && playback.clip().equals(clipId)) {
            ACTIVE.put(animal, new Active(clipId, playback.token()));
            return;
        }
        // Never interrupt an attack or another addon's equal/higher-priority action.
        if (playback != null && playback.priority() >= 5
            && !playback.clip().getNamespace().equals(FaunaSpecies.NAMESPACE)) return;

        if (active != null) api.stop(animal, active.token());
        api.play(animal, clipId, 5, 1200)
            .ifPresent(token -> ACTIVE.put(animal, new Active(clipId, token)));
    }

    private static FaunaRoutineClips.Routine desired(WildSpeciesEntity animal) {
        if (!animal.onGround() || animal.isInWater() || animal.getTarget() != null
            || !animal.getNavigation().isDone()
            || animal.getDeltaMovement().horizontalDistanceSqr() > .0025) return null;

        var snapshot = CoreFaunaBridge.contract().behavior(animal).orElse(null);
        if (snapshot == null) return null;
        FaunaRoutineClips.Routine routine = switch (snapshot.mode()) {
            case REST -> FaunaRoutineClips.Routine.REST;
            case FORAGE -> snapshot.profile().groundForaging() ? FaunaRoutineClips.Routine.FORAGE : null;
            case GUARD -> FaunaRoutineClips.Routine.GUARD;
            case RIVAL -> FaunaRoutineClips.Routine.RIVAL;
            case IDLE, HERD, FOLLOW_PARENT -> FaunaRoutineClips.Routine.IDLE;
            default -> null;
        };
        return routine != null && FaunaRoutineClips.forSpecies(animal.profile().path()).containsKey(routine)
            ? routine : null;
    }
}
