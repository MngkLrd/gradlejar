package dev.minemods.worldlogic.fauna.api;

import dev.minemods.worldlogic.api.WorldLogicCapabilities;
import net.minecraft.resources.ResourceLocation;
import java.util.List;
import java.util.Optional;

/** Addon content capability: immutable declarations, not simulation state. */
public interface FaunaContent {
    WorldLogicCapabilities.Key<FaunaContent> KEY=new WorldLogicCapabilities.Key<>(
        ResourceLocation.parse("worldlogic_fauna:species_content"),1,FaunaContent.class);
    List<FaunaSpecies.Profile> all();
    Optional<FaunaSpecies.Profile> find(String id);
    Optional<FaunaEcologyPresets.Preset> ecologyPreset(String id);
    Optional<FaunaBehaviorPresets.Preset> behaviorPreset(String id);
    Optional<FaunaInteractionPresets.Preset> interactionPreset(String id);
}
