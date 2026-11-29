package dev.minemods.worldlogic.api;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import dev.minemods.worldlogic.FaunaRuntime;

/** Core-owned land ecology. Addons provide immutable species declarations, not duplicate physiology. */
public final class WorldLogicFauna {
 private WorldLogicFauna(){}
 public static final int API_VERSION=1,API_REVISION=4;
 public enum Diet{HERBIVORE,OMNIVORE,CARNIVORE}
 public enum Social{HERD,FAMILY,SOLITARY}
 public enum LifeStage{JUVENILE,ADULT,OLD}
 public enum Sex{FEMALE,MALE}
 public record IndividualSnapshot(Sex sex,double caution,double socialRank,int restDebt,Optional<UUID> partner,Optional<UUID> sire,Optional<BlockPos> shelter,Optional<BlockPos> pasture){}
 public enum Activity{DAY,NIGHT,ANY}
 public enum Mode{IDLE,HERD,FLEE,FOLLOW_PARENT,FORAGE,REST,TERRITORY,ENGAGED,GUARD,RIVAL}
 public enum Defense{NONE,ESCORT,DEFEND}
 public record InteractionProfile(boolean packHunting,int maxPack,Defense defense,boolean rivalry){public InteractionProfile{Objects.requireNonNull(defense);if(maxPack<1||maxPack>8||packHunting&&maxPack<2||!packHunting&&maxPack!=1)throw new IllegalArgumentException("pack size");}}
 public record InteractionSnapshot(InteractionProfile profile,Optional<UUID> huntTarget,Optional<UUID> protectedChild,Optional<UUID> rival,long yieldTicks){}
 /** Actual registered block IDs. Optional cover is required if supplied; snow cover otherwise only by explicit opt-in. */
 public record ForageSource(ResourceLocation substrate,Optional<ResourceLocation> cover,boolean allowSnow){public ForageSource{Objects.requireNonNull(substrate);Objects.requireNonNull(cover);}}
 public record ForageProfile(Set<ForageSource> sources){public ForageProfile{sources=Set.copyOf(sources);if(sources.isEmpty()||sources.size()>32)throw new IllegalArgumentException("Forage sources");}}
 public record BehaviorProfile(Activity activity,boolean groundForaging,boolean fearPlayers,int territoryRadius,int perceptionRadius){
  public BehaviorProfile{Objects.requireNonNull(activity);if(territoryRadius<16||territoryRadius>128||perceptionRadius<6||perceptionRadius>24)throw new IllegalArgumentException("Behavior range");}
 }
 public record BehaviorSnapshot(Mode mode,long threatMemoryTicks,Optional<UUID> parent,BlockPos home,BehaviorProfile profile){}
 public record Profile(Diet diet,Social social,Set<ResourceLocation> biomes,Set<ResourceLocation> food,Set<ResourceLocation> prey,
   int maturityDays,int lifespanDays,int gestationDays,int birthIntervalDays,int groupLimit,boolean taming,
   double minThermal,double maxThermal,double minMoisture,double maxMoisture){
  public Profile{
   Objects.requireNonNull(diet);Objects.requireNonNull(social);
   biomes=Set.copyOf(biomes);food=Set.copyOf(food);prey=Set.copyOf(prey);
   if(maturityDays<1||maturityDays>120||lifespanDays<=maturityDays+4||lifespanDays>1000||gestationDays<1||gestationDays>60||
      birthIntervalDays<2||birthIntervalDays>120||groupLimit<2||groupLimit>32||
      !Double.isFinite(minThermal)||!Double.isFinite(maxThermal)||minThermal< -1||maxThermal>1||minThermal>maxThermal||
      !Double.isFinite(minMoisture)||!Double.isFinite(maxMoisture)||minMoisture<0||maxMoisture>1||minMoisture>maxMoisture||
      diet==Diet.HERBIVORE&&!prey.isEmpty())throw new IllegalArgumentException("Invalid ecology profile");
  }
 }
 public record Snapshot(ResourceLocation species,LifeStage stage,long ageTicks,int hunger,int trust,boolean managed,
                        long pregnancyTicks,long breedingCooldownTicks,boolean nativeReproduction){}
 public record Habitat(ResourceLocation biome,boolean suitable,boolean climateKnown,String reason){}
 /** The addon constructs an unspawned child and applies synchronized visual/attribute growth.
  * Core owns all age, gestation, pairing and world insertion. Callbacks run on the server thread. */
 public interface LifecycleAdapter{
  PathfinderMob offspring(ServerLevel level,PathfinderMob parent,Optional<PathfinderMob> loadedMate);
  void applyStage(PathfinderMob animal,LifeStage stage);
 }
 public record Population(ResourceLocation species,int regionX,int regionZ,boolean fullyLoaded,int wild,int managed,long nextSurveyTicks){}
 public interface Contract{
  void registerSpecies(ResourceLocation species,Profile profile);
  void registerLifecycle(ResourceLocation species,LifecycleAdapter adapter);
  void registerBehavior(ResourceLocation species,BehaviorProfile profile);
  Optional<BehaviorSnapshot> behavior(PathfinderMob animal);
  Optional<IndividualSnapshot> individual(PathfinderMob animal);
  OptionalInt forageReserve(ServerLevel level,BlockPos ground);
  void registerForage(ResourceLocation species,ForageProfile profile);
  OptionalInt forageReserve(ServerLevel level,BlockPos ground,ResourceLocation species);
  void registerInteractions(ResourceLocation species,InteractionProfile profile);
  Optional<InteractionSnapshot> interactions(PathfinderMob animal);
  Optional<Profile> profile(ResourceLocation species);
  Optional<Snapshot> snapshot(PathfinderMob animal,UUID observer);
  Optional<Habitat> habitat(ServerLevel level,BlockPos pos,ResourceLocation species);
  Optional<Population> population(ServerLevel level,BlockPos pos,ResourceLocation species);
 }
 public static final WorldLogicCapabilities.Key<Contract> KEY=new WorldLogicCapabilities.Key<>(ResourceLocation.fromNamespaceAndPath("worldlogic","fauna_ecology"),1,Contract.class);
 public static void register(){WorldLogicCapabilities.register(KEY,API_REVISION,"worldlogic",new Contract(){
  public void registerSpecies(ResourceLocation species,Profile profile){FaunaRuntime.registerSpecies(species,profile);}
  public void registerLifecycle(ResourceLocation species,LifecycleAdapter adapter){FaunaRuntime.registerLifecycle(species,adapter);}
  public void registerBehavior(ResourceLocation species,BehaviorProfile profile){dev.minemods.worldlogic.FaunaBehavior.register(species,profile);}
  public Optional<BehaviorSnapshot> behavior(PathfinderMob animal){return dev.minemods.worldlogic.FaunaBehavior.snapshot(animal);}
  public Optional<IndividualSnapshot> individual(PathfinderMob animal){return dev.minemods.worldlogic.FaunaSocial.snapshot(animal);}
  public OptionalInt forageReserve(ServerLevel level,BlockPos ground){return FaunaRuntime.forageReserve(level,ground);}
  public void registerForage(ResourceLocation species,ForageProfile profile){FaunaRuntime.registerForage(species,profile);}
  public OptionalInt forageReserve(ServerLevel level,BlockPos ground,ResourceLocation species){return FaunaRuntime.forageReserve(level,ground,species);}
  public void registerInteractions(ResourceLocation species,InteractionProfile profile){dev.minemods.worldlogic.FaunaInteractions.register(species,profile);}
  public Optional<InteractionSnapshot> interactions(PathfinderMob animal){return dev.minemods.worldlogic.FaunaInteractions.snapshot(animal);}
  public Optional<Population> population(ServerLevel level,BlockPos pos,ResourceLocation species){return FaunaRuntime.population(level,pos,species);}
  public Optional<Profile> profile(ResourceLocation species){return FaunaRuntime.profile(species);}
  public Optional<Snapshot> snapshot(PathfinderMob animal,UUID observer){return FaunaRuntime.snapshot(animal,observer);}
  public Optional<Habitat> habitat(ServerLevel level,BlockPos pos,ResourceLocation species){return FaunaRuntime.habitat(level,pos,species);}
 });}
}
