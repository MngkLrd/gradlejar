package dev.minemods.worldlogic.fauna.animation;

import dev.minemods.worldlogic.api.WorldLogicAnimations;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import dev.minemods.worldlogic.fauna.entity.WildSpeciesEntity;
import net.minecraft.resources.ResourceLocation;
import java.util.Objects;

/** Server-safe. No client types, animation clock, independent state or damage timing. */
public final class FaunaAnimationBridge {
    private static volatile WorldLogicAnimations.Contract contract;
    private FaunaAnimationBridge(){}
    public static void register(){
        if(contract!=null)throw new IllegalStateException("Fauna animations registered twice");
        var api=WorldLogicCapabilities.find(WorldLogicAnimations.KEY,2)
            .orElseThrow(()->new IllegalStateException("Fauna requires Core animations v1 rev2 (species routines and grounded rest)"));
        FaunaMotionClips.attacks().forEach((species,clip)->api.registerClip(id(species),clip));
        FaunaRoutineClips.all().forEach((species,routines)->routines.forEach((routine,clip)->{
            var clipId=routineId(species,routine);
            api.registerClip(clipId,clip);
            api.registerRoutine(ResourceLocation.fromNamespaceAndPath(FaunaSpecies.NAMESPACE,species),routine,clipId);
        }));
        contract=api;
    }
    public static WorldLogicAnimations.Contract contract(){return Objects.requireNonNull(contract,"Fauna animation registration missing");}
    public static ResourceLocation id(String species){return ResourceLocation.fromNamespaceAndPath(FaunaSpecies.NAMESPACE,FaunaMotionClips.path(species));}
    public static ResourceLocation routineId(String species,WorldLogicAnimations.Routine routine){return ResourceLocation.fromNamespaceAndPath(FaunaSpecies.NAMESPACE,FaunaRoutineClips.path(species,routine));}
    /** A successful native melee hit already occurred; this visual is recovery/follow-through only. */
    public static void acceptedHit(WildSpeciesEntity animal){
        if(animal.level().isClientSide||!animal.isAlive()||animal.isBaby())return;
        FaunaMotionClips.attack(animal.profile().path()).ifPresent(clip->
            contract().play(animal,id(animal.profile().path()),60,clip.lengthTicks()));
    }
}
