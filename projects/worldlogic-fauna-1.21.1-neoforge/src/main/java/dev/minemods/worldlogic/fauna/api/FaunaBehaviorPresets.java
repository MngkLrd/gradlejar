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
    private static final Map<String,Preset> PRESETS=Map.of(
        FaunaSpecies.RED_DEER.id(),new Preset(Activity.DAY,true,true,64,20),
        FaunaSpecies.BROWN_BEAR.id(),new Preset(Activity.ANY,false,false,96,18),
        FaunaSpecies.WILD_BOAR.id(),new Preset(Activity.NIGHT,true,false,48,16),
        FaunaSpecies.LYNX.id(),new Preset(Activity.NIGHT,false,false,96,22),
        FaunaSpecies.RED_SQUIRREL.id(),new Preset(Activity.DAY,false,true,24,12),
        FaunaSpecies.MOOSE.id(),new Preset(Activity.ANY,true,false,96,20),
        FaunaSpecies.EUROPEAN_BISON.id(),new Preset(Activity.DAY,true,false,80,18),
        FaunaSpecies.AFRICAN_WILD_DOG.id(),new Preset(Activity.ANY,false,false,112,24)
    );
    public static Optional<Preset> find(String id){return Optional.ofNullable(id==null?null:PRESETS.get(id));}
    public static Map<String,Preset> all(){return PRESETS;}
    private FaunaBehaviorPresets(){}
}
