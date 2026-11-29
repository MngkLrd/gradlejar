package dev.minemods.worldlogic.fauna.api;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Explicit species opt-ins; Core owns the interactions and their outcomes. */
public final class FaunaInteractionPresets {
    public enum Defense { NONE, ESCORT, DEFEND }
    public record Preset(boolean packHunting,int maxPack,Defense defense,boolean rivalry) {
        public Preset {
            Objects.requireNonNull(defense);
            if(maxPack<1||maxPack>8||(packHunting?maxPack<2:maxPack!=1))
                throw new IllegalArgumentException("Invalid pack size");
        }
    }
    private static final Map<String,Preset> PRESETS=Map.of(
        FaunaSpecies.RED_DEER.id(),new Preset(false,1,Defense.ESCORT,true),
        FaunaSpecies.BROWN_BEAR.id(),new Preset(false,1,Defense.DEFEND,false),
        FaunaSpecies.WILD_BOAR.id(),new Preset(false,1,Defense.DEFEND,true),
        FaunaSpecies.LYNX.id(),new Preset(false,1,Defense.DEFEND,false),
        FaunaSpecies.RED_SQUIRREL.id(),new Preset(false,1,Defense.ESCORT,false),
        FaunaSpecies.MOOSE.id(),new Preset(false,1,Defense.DEFEND,true),
        FaunaSpecies.EUROPEAN_BISON.id(),new Preset(false,1,Defense.DEFEND,true),
        FaunaSpecies.AFRICAN_WILD_DOG.id(),new Preset(true,4,Defense.DEFEND,false)
    );
    public static Optional<Preset> find(String id){return Optional.ofNullable(id==null?null:PRESETS.get(id));}
    public static Map<String,Preset> all(){return PRESETS;}
    private FaunaInteractionPresets(){}
}
