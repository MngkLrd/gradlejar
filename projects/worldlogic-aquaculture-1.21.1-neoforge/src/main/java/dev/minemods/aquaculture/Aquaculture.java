package dev.minemods.aquaculture;
import com.mojang.brigadier.Command;
import dev.minemods.worldlogic.api.WorldLogicApi;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.*;
import java.util.function.Supplier;

@Mod(Aquaculture.MOD_ID)
public final class Aquaculture {
 public static final String MOD_ID="worldlogic_aqua";
 // Keep established registry IDs for existing worlds and food tags.
 public static final String ID="aquaculture";
 public static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
 public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,ID);
 public static final Supplier<Item> STONE_SPEAR=ITEMS.register("stone_spear",()->new StoneSpear(new Item.Properties().durability(48)));
 public static final Supplier<EntityType<ThrownStoneSpear>> SPEAR_PROJECTILE=ENTITIES.register("thrown_stone_spear",()->EntityType.Builder.<ThrownStoneSpear>of(ThrownStoneSpear::new,MobCategory.MISC).sized(.25f,.25f).clientTrackingRange(6).updateInterval(1).build(ID+":thrown_stone_spear"));
 public static final Map<String,Supplier<EntityType<Cod>>> TYPES=new LinkedHashMap<>();
 public static final Supplier<EntityType<RoeClutch>> ROE=ENTITIES.register("roe_clutch",()->EntityType.Builder.<RoeClutch>of(RoeClutch::new,MobCategory.MISC).sized(.65f,.35f).clientTrackingRange(6).build(ID+":roe_clutch"));
 public static final Map<MarineSpecies,Supplier<EntityType<MarineAnimal>>> MARINE=new EnumMap<>(MarineSpecies.class);
 public static final Map<String,Supplier<Item>> RAW=new LinkedHashMap<>(),COOKED_WHOLE=new LinkedHashMap<>();
 public static final Map<String,Supplier<Item>> RAW_PORTIONS=new LinkedHashMap<>(),COOKED_PORTIONS=new LinkedHashMap<>();
 static {
  for(MarineSpecies s:MarineSpecies.values()){
   MARINE.put(s,ENTITIES.register(s.id,()->EntityType.Builder.<MarineAnimal>of((type,level)->new MarineAnimal(type,level,s),MobCategory.WATER_CREATURE)
    .sized(s.width,s.height).clientTrackingRange(s.whale()?12:8).build(ID+":"+s.id)));
  }
  for(Species s:Species.ALL){
   TYPES.put(s.id(),ENTITIES.register(s.id(),()->EntityType.Builder.<Cod>of(Fish::new,MobCategory.WATER_AMBIENT)
    .sized((float)Math.max(.22,s.width()*1.7),(float)Math.max(.18,s.height())).clientTrackingRange(6).build(ID+":"+s.id())));
   RAW.put(s.id(),ITEMS.register("raw_"+s.id(),()->new RawFish(new Item.Properties().stacksTo(1))));
   COOKED_WHOLE.put(s.id(),ITEMS.register("cooked_"+s.id(),()->new RawFish(new Item.Properties().stacksTo(1))));
   RAW_PORTIONS.put(s.id(),ITEMS.register("raw_"+s.id()+"_portion",()->new FishPortion(s,dev.minemods.aquaculture.api.AquaApi.Preparation.RAW)));
   COOKED_PORTIONS.put(s.id(),ITEMS.register("cooked_"+s.id()+"_portion",()->new FishPortion(s,dev.minemods.aquaculture.api.AquaApi.Preparation.COOKED)));
  }
 }
 public static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,ID);
 public static final Map<String,Supplier<Item>> EGGS=new LinkedHashMap<>();
 static {
  for(Species s:Species.ALL)EGGS.put(s.id(),ITEMS.register(s.id()+"_spawn_egg",()->new net.neoforged.neoforge.common.DeferredSpawnEggItem(TYPES.get(s.id()),s.color()&0xffffff,0xd4c4a0,new Item.Properties())));
  int[] colors={0x697881,0x806f58,0x819ba9,0x536171,0x3c617f,0x657040,0x947352,0x454954};
  for(MarineSpecies s:MarineSpecies.values())EGGS.put(s.id,ITEMS.register(s.id+"_spawn_egg",()->new net.neoforged.neoforge.common.DeferredSpawnEggItem(MARINE.get(s),colors[s.ordinal()],0xd5d9d4,new Item.Properties())));
 }
 public static final Supplier<CreativeModeTab> AQUA_TAB=TABS.register("aqua",()->CreativeModeTab.builder()
  .title(Component.translatable("itemGroup.aquaculture.aqua")).icon(()->new ItemStack(RAW.get("perch").get()))
  .displayItems((parameters,output)->{output.accept(STONE_SPEAR.get());for(Species s:Species.ALL){output.accept(WholeFishCooking.example(s));output.accept(WholeFishCooking.cook(WholeFishCooking.example(s),s));}EGGS.values().forEach(item->output.accept(item.get()));for(Species s:Species.ALL){output.accept(FishPortions.stack(s,dev.minemods.aquaculture.api.AquaApi.Preparation.RAW,100));output.accept(FishPortions.stack(s,dev.minemods.aquaculture.api.AquaApi.Preparation.COOKED,80));}}).build());
 public Aquaculture(IEventBus bus){
  ENTITIES.register(bus);ITEMS.register(bus);TABS.register(bus);FishCooking.SERIALIZERS.register(bus);bus.addListener(this::attributes);
  bus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event)->event.enqueueWork(()->{AquaPhysical.register();AquaSpearMotion.register();dev.minemods.aquaculture.api.AquaApi.register();dev.minemods.worldlogic.api.WorldLogicRecipes.registerProcessingProvider(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MOD_ID,"fish_cutting"),FishPortions::processing);}));
  NeoForge.EVENT_BUS.addListener(AquaBreathing::breathe);NeoForge.EVENT_BUS.addListener(AquaBreathing::drown);NeoForge.EVENT_BUS.addListener(AquaFishing::onFished);NeoForge.EVENT_BUS.addListener(AquaSpawns::filter);NeoForge.EVENT_BUS.addListener(AquaSpawns::placement);NeoForge.EVENT_BUS.addListener(PopulationRuntime::tick);NeoForge.EVENT_BUS.addListener(PopulationRuntime::load);NeoForge.EVENT_BUS.addListener(PopulationRuntime::unload);NeoForge.EVENT_BUS.addListener(this::drops);NeoForge.EVENT_BUS.addListener(this::commands);
 }
 private void attributes(EntityAttributeCreationEvent e){
  for(MarineSpecies s:MarineSpecies.values())e.put(MARINE.get(s).get(),MarineAnimal.attributes(s).build());
  for(Species s:Species.ALL)e.put(TYPES.get(s.id()).get(),Cod.createAttributes().build());
 }
 public static Species species(Entity entity){
  for(var entry:TYPES.entrySet())if(entity.getType()==entry.getValue().get())return Species.BY_ID.get(entry.getKey());
  return null;
 }
 public static CompoundTag traits(Fish fish,Species s){
  CompoundTag tag=fish.getPersistentData();
  if(!tag.contains("wl_fish_mass_kg")){
   var random=fish.getRandom();
   double f=Math.pow(random.nextDouble(),2.8);
   double mass=s.minKg()+(s.maxKg()-s.minKg())*f;
   double ratio=Math.cbrt(mass/s.maxKg());
   tag.putDouble("wl_fish_mass_kg",mass);FishMass.mark(tag);
   tag.putDouble("wl_fish_length_m",Math.max(.05,s.adultLength()*ratio));
   tag.putInt("wl_fish_age_years",Math.max(1,(int)Math.round(1+8*f)));
   tag.putBoolean("wl_fish_female",random.nextBoolean());
   tag.putString("wl_fish_species",s.id());
   tag.putDouble("wl_fish_health",1);
  }
  FishMass.migrate(tag,s);
  fish.syncVisualLength(s,tag);
  return tag;
 }
 public static boolean water(ServerLevel level,BlockPos pos){
  return !level.isOutsideBuildHeight(pos)&&level.hasChunkAt(pos)&&level.getFluidState(pos).is(FluidTags.WATER);
 }
 public static int depth(ServerLevel level,BlockPos pos){
  if(!water(level,pos))return 0;
  int count=1;
  for(int i=1;i<=16&&water(level,pos.above(i));i++)count++;
  for(int i=1;i<=16&&water(level,pos.below(i));i++)count++;
  return count;
 }
 public record Habitat(WorldLogicApi.WaterKind kind,double temp,double salt,double risk,int depth){}
 public static Habitat habitat(ServerLevel level,BlockPos pos){
  if(!water(level,pos))return null;
  var profile=WorldLogicApi.waterProfile(level,pos);
  var env=WorldLogicApi.environment(level,pos);
  if(env.isEmpty())return null;
  // Air-derived estimate, not an authoritative water temperature.
  double temp=Math.max(-2,Math.min(36,env.get().ambientCelsiusEstimate()*.75+4));
  return new Habitat(profile.kind(),temp,profile.salinityGkg(),profile.contaminationRisk(),depth(level,pos));
 }
 public static Species choose(Habitat h,net.minecraft.util.RandomSource random){
  return SpawnSelection.choose(h,Map.of(),random);
 }
 public static BlockPos findWaterColumn(ServerLevel level,int x,int z,int nearY){
  BlockPos probe=new BlockPos(x,nearY,z);
  if(!level.hasChunkAt(probe))return null;
  // First inspect the player's vertical band, then the actual water surface below vegetation/ice.
  int top=level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z)-1;
  for(int start:new int[]{nearY,top}){
   for(int offset=0;offset<=10;offset++){
    BlockPos pos=new BlockPos(x,start-offset,z);
    if(Math.abs(pos.getY()-nearY)>48||level.isOutsideBuildHeight(pos))continue;
    if(water(level,pos))return pos;
   }
  }
  return null;
 }
 public static Fish spawn(ServerLevel level,BlockPos pos,Species s,Habitat h){
  if(s==null||h==null||!water(level,pos)||!s.suitable(h.kind,h.temp,h.salt,h.risk,h.depth))return null;
  var entity=TYPES.get(s.id()).get().create(level);
  if(!(entity instanceof Fish fish))return null;
  fish.moveTo(pos.getX()+.5,pos.getY()+.1,pos.getZ()+.5,level.random.nextFloat()*360,0);
  if(!level.noCollision(fish)||!FishWater.contact(fish))return null;
  traits(fish,s);
  fish.setPersistenceRequired();
  if(!level.addFreshEntity(fish))return null;
  PopulationData.get(level).observe(fish.getUUID(),PopulationData.area(pos,h.kind()),s);
  return fish;
 }
 public static ItemStack catchStack(Fish fish,Species s){
  var stack=new ItemStack(RAW.get(s.id()).get());
  stack.set(DataComponents.CUSTOM_DATA,CustomData.of(traits(fish,s).copy()));
  return stack;
 }
 private void drops(LivingDropsEvent e){
  if(!(e.getEntity() instanceof Fish fish))return;
  Species s=species(fish);if(s==null)return;
  // Predation consumes an actual fish rather than generating a second catch item.
  if(e.getSource().getEntity() instanceof MarineAnimal){e.getDrops().clear();return;}
  if(e.getSource().getEntity() instanceof Fish hunter&&species(hunter)!=null&&species(hunter).diet().equals("predator")){
   e.getDrops().clear();return;
  }
  if(e.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player&&fish.level() instanceof ServerLevel l){
   var profile=WorldLogicApi.waterProfile(l,fish.blockPosition());
   AquaEcologyData.get(l).harvest(fish.blockPosition(),profile.kind(),s,l.getGameTime());
  }
  e.getDrops().removeIf(drop->drop.getItem().is(Items.COD)||drop.getItem().is(Items.COOKED_COD));
  e.getDrops().add(new ItemEntity(fish.level(),fish.getX(),fish.getY(),fish.getZ(),catchStack(fish,s)));
 }
 private static int qaFailure(net.minecraft.commands.CommandSourceStack source,Throwable failure){
  com.mojang.logging.LogUtils.getLogger().error("Aqua QA assertion failed",failure);
  source.sendFailure(Component.literal("AQUA_QA_FAIL "+failure.getClass().getSimpleName()+": "+String.valueOf(failure.getMessage())));
  return 0;
 }
 private void commands(RegisterCommandsEvent e){
  e.getDispatcher().register(Commands.literal("aquaculture").requires(src->src.hasPermission(2))
   .then(Commands.literal("skewer_selftest").executes(c->{try{SkewerChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}c.getSource().sendSuccess(()->Component.literal("AQUA_SKEWER_PASS"),false);return Command.SINGLE_SUCCESS;}))
   .then(Commands.literal("fishing_selftest").executes(c->{try{FishingChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}c.getSource().sendSuccess(()->Component.literal("AQUA_FISHING_PASS"),false);return Command.SINGLE_SUCCESS;}))
   .then(Commands.literal("portion_selftest").executes(c->{
    try{PortionChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}
    c.getSource().sendSuccess(()->Component.literal("AQUA_PORTION_36_PASS"),false);return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("river_selftest").executes(c->{
    try{RiverChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}
    c.getSource().sendSuccess(()->Component.literal("AQUA_RIVER_CURRENT_PASS"),false);return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("coast_bite_selftest").executes(c->{
    try{CoastBiteChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}
    c.getSource().sendSuccess(()->Component.literal("AQUA_COAST_BITE_PASS"),false);return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("content_selftest").executes(c->{
    try{AquaContentChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}
    c.getSource().sendSuccess(()->Component.literal("AQUA_CONTENT_189_PASS"),false);return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("physical_selftest").executes(c->{
    try{AquaPhysicalChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}c.getSource().sendSuccess(()->Component.literal("AQUA_PHYSICAL_PASS"),false);return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("marine_selftest").executes(c->{
    try{MarineChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}c.getSource().sendSuccess(()->Component.literal("AQUA_MARINE_PASS"),false);return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("population_tick_prepare").executes(c->{
    try{PopulationTickChecks.prepare(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}c.getSource().sendSuccess(()->Component.literal("AQUA_POPULATION_TICK_READY"),false);return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("population_tick_verify").executes(c->{
    try{PopulationTickChecks.verify(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}c.getSource().sendSuccess(()->Component.literal("AQUA_POPULATION_NO_PLAYER_PASS"),false);return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("population_selftest").executes(c->{
    try{PopulationChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}
    c.getSource().sendSuccess(()->Component.literal("AQUA_POPULATION_PASS"),false);
    return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("population").executes(c->{
    var l=c.getSource().getLevel();var p=BlockPos.containing(c.getSource().getPosition());var h=habitat(l,p);
    if(h==null)return 0;var data=PopulationData.get(l);var area=PopulationData.area(p,h.kind());
    var list=new java.util.LinkedHashMap<String,Integer>();for(Species s:Species.ALL){int n=data.total(area,s.id());if(n>0)list.put(s.id(),n);}
    c.getSource().sendSuccess(()->Component.literal("Aqua population (fish + reserved eggs): "+list),false);return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("ecology_selftest").executes(c->{
    try{EcologyChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}
    c.getSource().sendSuccess(()->Component.literal("AQUA_ECOLOGY_PASS"),false);
    return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("ecology").executes(c->{
    var l=c.getSource().getLevel();var p=BlockPos.containing(c.getSource().getPosition());
    var h=habitat(l,p);if(h==null){c.getSource().sendFailure(Component.literal("No loaded water at command position"));return 0;}
    var data=AquaEcologyData.get(l);var now=l.getGameTime();var kind=h.kind();
    c.getSource().sendSuccess(()->Component.literal("Aqua "+kind+" plants="+data.foodAvailable(p,kind,AquaEcologyData.Food.PLANTS,now)+" plankton="+data.foodAvailable(p,kind,AquaEcologyData.Food.PLANKTON,now)+" benthos="+data.foodAvailable(p,kind,AquaEcologyData.Food.BENTHOS,now)+" harvest="+data.pressures(p,kind,now)),false);
    return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("visual_selftest").executes(c->{
    try{FishVisualChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}
    c.getSource().sendSuccess(()->Component.literal("AQUA_VISUAL_ASSETS_SIZE_36_PASS"),false);
    return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("spawn_selftest").executes(c->{
    try{SpawnChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}
    c.getSource().sendSuccess(()->Component.literal("AQUA_SPAWN_36_PASS"),false);
    return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("habitat").executes(c->{
    var l=c.getSource().getLevel();
    var pos=BlockPos.containing(c.getSource().getPosition());
    var h=habitat(l,pos);
    if(h==null){c.getSource().sendFailure(Component.literal("No loaded water at command position"));return 0;}
    c.getSource().sendSuccess(()->Component.literal(h.toString()+AquaPhysical.describe(h)+" eligible="+SpawnSelection.probabilities(h,Map.of())),false);
    return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("water_selftest").executes(c->{
    try{WaterChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}
    c.getSource().sendSuccess(()->Component.literal("AQUA_NATIVE_FISH_WATER_PASS"),false);
    return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("feeding_selftest").executes(c->{
    try{FeedingChecks.run(c.getSource().getLevel());}catch(RuntimeException|LinkageError failure){return qaFailure(c.getSource(),failure);}
    c.getSource().sendSuccess(()->Component.literal("AQUACULTURE_FEEDING_36_PASS"),false);
    return Command.SINGLE_SUCCESS;
   }))
   .then(Commands.literal("selftest").executes(c->{
    int count=0;var level=c.getSource().getLevel();
    for(Species s:Species.ALL){
     var kind=s.region().startsWith("marine")?WorldLogicApi.WaterKind.SEA:s.region().equals("wetland")?WorldLogicApi.WaterKind.WETLAND:WorldLogicApi.WaterKind.LAKE;
     double temp=(s.minTemp()+s.maxTemp())/2,salt=(s.minSalt()+s.maxSalt())/2;
     if(!s.suitable(kind,temp,salt,.1,s.minDepth())||s.suitable(WorldLogicApi.WaterKind.NONE,temp,salt,.1,s.minDepth())||s.suitable(kind,temp,salt,1.01,s.minDepth())||s.suitable(kind,temp,salt,.1,0))throw new IllegalStateException("habitat "+s.id());
     var entity=TYPES.get(s.id()).get().create(level);
     if(!(entity instanceof Fish f))throw new IllegalStateException("entity "+s.id());
     var stack=catchStack(f,s);
     if(stack.isEmpty()||!stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().contains("wl_fish_mass_kg")||species(f)!=s)throw new IllegalStateException("traits "+s.id());
     f.discard();count++;
    }
    if(count!=36)throw new IllegalStateException("fish count "+count);
    c.getSource().sendSuccess(()->Component.literal("AQUACULTURE_36_SPECIES_TRAITS_HABITAT_PASS"),false);
    return Command.SINGLE_SUCCESS;
   })));
 }
}

