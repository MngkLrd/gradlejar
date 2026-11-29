package dev.minemods.worldlogic.fauna.api;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Species-owned tuning only. Core implements behavior, perception and needs. */
public final class FaunaBehaviorPresets {
    public enum Activity { DAY, NIGHT, ANY }
    public record Preset(Activity activity, boolean groundForaging, boolean fearPlayers,
                         int territoryRadius, int perceptionRadius) {
        public Preset {
            Objects.requireNonNull(activity);
            if(territoryRadius<16||territoryRadius>128||perceptionRadius<6||perceptionRadius>24)
                throw new IllegalArgumentException("Invalid Core behavior ranges");
        }
    }
    private static final Map<String,Preset> PRESETS=Map.ofEntries(
        Map.entry(FaunaSpecies.RED_DEER.id(),new Preset(Activity.DAY,true,true,64,20)),
        Map.entry(FaunaSpecies.BROWN_BEAR.id(),new Preset(Activity.ANY,false,false,96,18)),
        Map.entry(FaunaSpecies.WILD_BOAR.id(),new Preset(Activity.NIGHT,true,false,48,16)),
        Map.entry(FaunaSpecies.LYNX.id(),new Preset(Activity.NIGHT,false,false,96,22)),
        Map.entry(FaunaSpecies.RED_SQUIRREL.id(),new Preset(Activity.DAY,false,true,24,12)),
        Map.entry(FaunaSpecies.MOOSE.id(),new Preset(Activity.ANY,true,false,96,20)),
        Map.entry(FaunaSpecies.EUROPEAN_BISON.id(),new Preset(Activity.DAY,true,false,80,18)),
        Map.entry(FaunaSpecies.AFRICAN_WILD_DOG.id(),new Preset(Activity.ANY,false,false,112,24)),
        Map.entry(FaunaSpecies.REINDEER.id(),new Preset(Activity.ANY,true,true,96,20)),
        Map.entry(FaunaSpecies.SAIGA.id(),new Preset(Activity.DAY,true,true,80,20)),
        Map.entry(FaunaSpecies.SNOW_LEOPARD.id(),new Preset(Activity.NIGHT,false,false,112,24)),
        Map.entry(FaunaSpecies.BADGER.id(),new Preset(Activity.NIGHT,false,false,40,14)),
        Map.entry(FaunaSpecies.WOLVERINE.id(),new Preset(Activity.ANY,false,false,112,22)),
        Map.entry(FaunaSpecies.MUSK_OX.id(),new Preset(Activity.ANY,true,false,80,18)),
        Map.entry(FaunaSpecies.LEMMING.id(),new Preset(Activity.ANY,true,true,16,8)),
        Map.entry(FaunaSpecies.WILDEBEEST.id(),new Preset(Activity.DAY,true,false,112,20)),
        Map.entry(FaunaSpecies.SPOTTED_HYENA.id(),new Preset(Activity.NIGHT,false,false,112,24))
    );
    public static Optional<Preset> find(String id){return Optional.ofNullable(id==null?null:PRESETS.get(id));}
    public static Map<String,Preset> all(){return PRESETS;}
    private FaunaBehaviorPresets(){}
}
