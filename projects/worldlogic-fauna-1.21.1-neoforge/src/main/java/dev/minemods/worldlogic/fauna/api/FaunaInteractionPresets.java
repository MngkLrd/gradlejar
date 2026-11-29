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
    private static final Map<String,Preset> PRESETS=Map.ofEntries(
        Map.entry(FaunaSpecies.RED_DEER.id(),new Preset(false,1,Defense.ESCORT,true)),
        Map.entry(FaunaSpecies.BROWN_BEAR.id(),new Preset(false,1,Defense.DEFEND,false)),
        Map.entry(FaunaSpecies.WILD_BOAR.id(),new Preset(false,1,Defense.DEFEND,true)),
        Map.entry(FaunaSpecies.LYNX.id(),new Preset(false,1,Defense.DEFEND,false)),
        Map.entry(FaunaSpecies.RED_SQUIRREL.id(),new Preset(false,1,Defense.ESCORT,false)),
        Map.entry(FaunaSpecies.MOOSE.id(),new Preset(false,1,Defense.DEFEND,true)),
        Map.entry(FaunaSpecies.EUROPEAN_BISON.id(),new Preset(false,1,Defense.DEFEND,true)),
        Map.entry(FaunaSpecies.AFRICAN_WILD_DOG.id(),new Preset(true,4,Defense.DEFEND,false)),
        Map.entry(FaunaSpecies.REINDEER.id(),new Preset(false,1,Defense.ESCORT,true)),
        Map.entry(FaunaSpecies.SAIGA.id(),new Preset(false,1,Defense.ESCORT,true)),
        Map.entry(FaunaSpecies.SNOW_LEOPARD.id(),new Preset(false,1,Defense.DEFEND,false)),
        Map.entry(FaunaSpecies.BADGER.id(),new Preset(false,1,Defense.DEFEND,false)),
        Map.entry(FaunaSpecies.WOLVERINE.id(),new Preset(false,1,Defense.DEFEND,false)),
        Map.entry(FaunaSpecies.MUSK_OX.id(),new Preset(false,1,Defense.DEFEND,true)),
        Map.entry(FaunaSpecies.LEMMING.id(),new Preset(false,1,Defense.NONE,false)),
        Map.entry(FaunaSpecies.WILDEBEEST.id(),new Preset(false,1,Defense.DEFEND,true)),
        Map.entry(FaunaSpecies.SPOTTED_HYENA.id(),new Preset(true,5,Defense.DEFEND,false))
    );
    public static Optional<Preset> find(String id){return Optional.ofNullable(id==null?null:PRESETS.get(id));}
    public static Map<String,Preset> all(){return PRESETS;}
    private FaunaInteractionPresets(){}
}
