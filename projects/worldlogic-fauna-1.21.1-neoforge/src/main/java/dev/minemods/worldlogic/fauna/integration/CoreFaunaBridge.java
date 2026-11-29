package dev.minemods.worldlogic.fauna.integration;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;
import dev.minemods.worldlogic.api.WorldLogicFauna;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import dev.minemods.worldlogic.fauna.api.FaunaContent;
import dev.minemods.worldlogic.fauna.api.FaunaInteractionPresets;
import dev.minemods.worldlogic.fauna.api.FaunaBehaviorPresets;
import java.util.List;
import dev.minemods.worldlogic.fauna.api.FaunaEcologyPresets;
import dev.minemods.worldlogic.fauna.entity.WildSpeciesEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Core owns all ecology state; this bridge registers content and visual lifecycle callbacks. */
public final class CoreFaunaBridge {
    private static volatile WorldLogicFauna.Contract contract;
    private static final WorldLogicFauna.LifecycleAdapter LIFECYCLE=new WorldLogicFauna.LifecycleAdapter(){
        @Override public PathfinderMob offspring(ServerLevel level,PathfinderMob parent,Optional<PathfinderMob> mate){
            if(!(parent instanceof WildSpeciesEntity animal)||parent.level()!=level||
                mate.filter(m->m.getType()!=parent.getType()||m.level()!=level).isPresent())return null;
            return animal.createOffspring(level);
        }
        @Override public void applyStage(PathfinderMob animal,WorldLogicFauna.LifeStage stage){
            if(!(animal instanceof WildSpeciesEntity wild))throw new IllegalArgumentException("Invalid Fauna lifecycle entity");
            wild.applyCoreStage(stage);
        }
    };
    public static void register(){
        if(contract!=null)throw new IllegalStateException("Fauna registered twice");
        var api=WorldLogicCapabilities.find(WorldLogicFauna.KEY,3)
            .orElseThrow(()->new IllegalStateException("Fauna requires Core 1.5.7 fauna_ecology v1 revision 3"));
        for(var p:FaunaSpecies.all()){
            var id=ResourceLocation.parse(p.id());
            var e=FaunaEcologyPresets.find(p.id()).orElseThrow();
            var profile=new WorldLogicFauna.Profile(WorldLogicFauna.Diet.valueOf(p.diet().name()),
                WorldLogicFauna.Social.valueOf(p.social().name()),ids(e.biomes()),ids(p.food()),ids(p.preyHints()),
                e.maturityDays(),e.lifespanDays(),e.gestationDays(),e.birthIntervalDays(),e.groupLimit(),e.taming(),
                e.minThermal(),e.maxThermal(),e.minMoisture(),e.maxMoisture());
            api.registerSpecies(id,profile);
            api.registerLifecycle(id,LIFECYCLE);
            var b=FaunaBehaviorPresets.find(p.id()).orElseThrow();
            api.registerBehavior(id,new WorldLogicFauna.BehaviorProfile(
                WorldLogicFauna.Activity.valueOf(b.activity().name()),b.groundForaging(),
                b.fearPlayers(),b.territoryRadius(),b.perceptionRadius()));
            var x=FaunaInteractionPresets.find(p.id()).orElseThrow();
            api.registerInteractions(id,new WorldLogicFauna.InteractionProfile(x.packHunting(),x.maxPack(),WorldLogicFauna.Defense.valueOf(x.defense().name()),x.rivalry()));
        }
        WorldLogicCapabilities.register(FaunaContent.KEY,FaunaSpecies.API_REVISION,FaunaSpecies.NAMESPACE,new FaunaContent(){
            public List<FaunaSpecies.Profile> all(){return FaunaSpecies.all();}
            public Optional<FaunaSpecies.Profile> find(String id){return FaunaSpecies.find(id);}
            public Optional<FaunaEcologyPresets.Preset> ecologyPreset(String id){return FaunaEcologyPresets.find(id);}
            public Optional<FaunaBehaviorPresets.Preset> behaviorPreset(String id){return FaunaBehaviorPresets.find(id);}
            public Optional<FaunaInteractionPresets.Preset> interactionPreset(String id){return FaunaInteractionPresets.find(id);}
        });
        contract=api;
    }
    private static Set<ResourceLocation> ids(Set<String> ids){return ids.stream().map(ResourceLocation::parse).collect(Collectors.toUnmodifiableSet());}
    public static WorldLogicFauna.Contract contract(){
        var value=contract;
        if(value==null)throw new IllegalStateException("Fauna ecology not registered");
        return value;
    }
    /** Read-only presentation. No goal selection, scans or state writes to Core. */
    public static void syncPresentation(WildSpeciesEntity animal,boolean syncSex){
        var api=contract;
        if(api==null)return;
        if(syncSex)api.individual(animal).ifPresent(s->animal.applyCoreSex(s.sex()));
        var mode=api.behavior(animal).map(WorldLogicFauna.BehaviorSnapshot::mode).orElse(WorldLogicFauna.Mode.IDLE);
        animal.applyCoreMode(mode);
    }
    static WorldLogicFauna.LifecycleAdapter lifecycle(){return LIFECYCLE;}
    private CoreFaunaBridge(){}
}
