package dev.minemods.worldlogic;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import dev.minemods.worldlogic.api.WorldLogicApi;
import dev.minemods.worldlogic.api.WorldLogicFauna.*;
import dev.minemods.worldlogic.mixin.MobGoalsAccess;

/** One persisted needs/lifecycle state, only loaded entity ticks. No offline catch-up. */
public final class FaunaRuntime {
 private FaunaRuntime(){}
 static final long DAY=24000L;
 static final String AGE="worldlogic_fauna_age",LIFE="worldlogic_fauna_lifespan",PREG="worldlogic_fauna_pregnancy",COOL="worldlogic_fauna_cooldown",TRUST="worldlogic_fauna_trust",HOME="worldlogic_fauna_home";
 private static final Map<ResourceLocation,Profile> PROFILES=new ConcurrentHashMap<>();
 private static final Map<ResourceLocation,LifecycleAdapter> ADAPTERS=new ConcurrentHashMap<>();
 private static final Map<PathfinderMob,LifeStage> APPLIED=new WeakHashMap<>();
 private static final String MATE="worldlogic_fauna_mate";
 private static ResourceLocation mc(String x){return ResourceLocation.withDefaultNamespace(x);}
 private static Set<ResourceLocation> ids(String... names){var out=new HashSet<ResourceLocation>();for(String n:names)out.add(ResourceLocation.parse(n.contains(":")?n:"minecraft:"+n));return Set.copyOf(out);}
 static{
  builtin("cow",Diet.HERBIVORE,Social.HERD,6,75,3,8,12,ids("wheat"),Set.of());
  builtin("sheep",Diet.HERBIVORE,Social.HERD,5,65,3,7,12,ids("wheat"),Set.of());
  builtin("pig",Diet.OMNIVORE,Social.FAMILY,4,55,2,6,10,ids("carrot","potato","beetroot"),Set.of());
  builtin("chicken",Diet.OMNIVORE,Social.HERD,3,35,1,4,12,ids("wheat_seeds","beetroot_seeds","melon_seeds","pumpkin_seeds"),Set.of());
  builtin("wolf",Diet.CARNIVORE,Social.FAMILY,7,80,3,12,6,ids("beef","chicken","mutton","porkchop","rabbit"),ids("sheep","rabbit","chicken"));
  builtin("fox",Diet.OMNIVORE,Social.FAMILY,5,55,2,9,6,ids("sweet_berries","glow_berries","chicken","rabbit"),ids("rabbit","chicken"));
 }
 private static void builtin(String id,Diet d,Social s,int maturity,int life,int gestation,int cooldown,int cap,Set<ResourceLocation> food,Set<ResourceLocation> prey){
  PROFILES.put(mc(id),new Profile(d,s,Set.of(),food,prey,maturity,life,gestation,cooldown,cap,true,-1,1,0,1));
 }
 public static void registerSpecies(ResourceLocation species,Profile p){
  Objects.requireNonNull(species);Objects.requireNonNull(p);
  if(species.getNamespace().equals("minecraft")||species.getNamespace().equals("worldlogic"))throw new IllegalArgumentException("Core-owned species");
  if(p.biomes().isEmpty())throw new IllegalArgumentException("Addon species requires explicit habitat biome IDs");
  var old=PROFILES.putIfAbsent(species,p);if(old!=null&&!old.equals(p))throw new IllegalArgumentException("Duplicate species "+species);
 }
 public static void registerLifecycle(ResourceLocation species,LifecycleAdapter adapter){
  if(!PROFILES.containsKey(species)||species.getNamespace().equals("minecraft")||species.getNamespace().equals("worldlogic"))throw new IllegalArgumentException("Addon registered profile required");
  if(ADAPTERS.putIfAbsent(species,Objects.requireNonNull(adapter))!=null)throw new IllegalArgumentException("Duplicate lifecycle "+species);
 }
 private static LifecycleAdapter adapter(PathfinderMob m){return ADAPTERS.get(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()));}
 public static void registerForage(ResourceLocation species,ForageProfile profile){FaunaForage.register(species,profile);}
 public static OptionalInt forageReserve(ServerLevel l,BlockPos ground,ResourceLocation species){return species!=null&&thread(l)&&PROFILES.containsKey(species)&&l.hasChunkAt(ground)&&!l.isOutsideBuildHeight(ground)?OptionalInt.of(FaunaForage.available(l,ground,species)):OptionalInt.empty();}
 public static OptionalInt forageReserve(ServerLevel l,BlockPos ground){return thread(l)&&l.hasChunkAt(ground)&&!l.isOutsideBuildHeight(ground)?OptionalInt.of(FaunaForage.available(l,ground)):OptionalInt.empty();}
 public static Optional<Population> population(ServerLevel l,BlockPos pos,ResourceLocation species){
  if(!thread(l)||!PROFILES.containsKey(species))return Optional.empty();
  return Optional.of(FaunaPopulation.population(l,pos,species));
 }
 public static Optional<Profile> profile(ResourceLocation id){return Optional.ofNullable(PROFILES.get(id));}
 static Profile profile(PathfinderMob m){return PROFILES.get(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()));}
 static boolean active(ServerLevel l){return l.dimension().equals(Level.OVERWORLD)&&NaturalWaterGeneration.enabled(l.getChunkSource().getGenerator())&&Rules.on("wild_herds");}
 static boolean managed(PathfinderMob m){return m.getPersistentData().getBoolean("worldlogic_herd_managed")||m.hasCustomName()||m.isLeashed()||m.isPersistenceRequired()||m.isVehicle()||m.isPassenger()||m instanceof TamableAnimal t&&t.isTame()||m instanceof Animal a&&a.isInLove();}
 static long age(PathfinderMob m,Profile p){return Math.max(0,m.getPersistentData().contains(AGE)?m.getPersistentData().getLong(AGE):m instanceof AgeableMob a&&a.isBaby()?Math.max(0,p.maturityDays()*DAY+a.getAge()):p.maturityDays()*DAY);}
 static long life(PathfinderMob m,Profile p){return m.getPersistentData().contains(LIFE)?m.getPersistentData().getLong(LIFE):p.lifespanDays()*DAY;}
 static LifeStage stage(PathfinderMob m,Profile p){return m instanceof AgeableMob a&&a.isBaby()||age(m,p)<p.maturityDays()*DAY?LifeStage.JUVENILE:age(m,p)>=life(m,p)*.8?LifeStage.OLD:LifeStage.ADULT;}
 static int hunger(PathfinderMob m){return Math.max(0,Math.min(100,m.getPersistentData().getInt("worldlogic_hunger")));}
 static void feed(PathfinderMob m,int amount){m.getPersistentData().putInt("worldlogic_hunger",Math.max(0,hunger(m)-Math.max(0,amount)));}
 private static boolean thread(ServerLevel l){return l.getServer().isSameThread();}
 public static Optional<Snapshot> snapshot(PathfinderMob m,UUID observer){
  var p=profile(m);if(p==null||!(m.level() instanceof ServerLevel l)||!thread(l))return Optional.empty();
  return Optional.of(new Snapshot(BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()),stage(m,p),age(m,p),hunger(m),trust(m,observer),managed(m),Math.max(0,m.getPersistentData().getLong(PREG)),Math.max(0,m.getPersistentData().getLong(COOL)),canReproduce(m)));
 }
 public static Optional<Habitat> habitat(ServerLevel l,BlockPos pos,ResourceLocation species){
  var p=PROFILES.get(species);if(p==null||!thread(l)||!l.hasChunkAt(pos)||l.isOutsideBuildHeight(pos))return Optional.empty();
  var id=l.getBiome(pos).unwrapKey().orElseThrow().location();
  boolean biome=p.biomes().isEmpty()?l.getBiome(pos).value().getMobSettings().getMobs(MobCategory.CREATURE).unwrap().stream().anyMatch(s->BuiltInRegistries.ENTITY_TYPE.getKey(s.type).equals(species)):p.biomes().contains(id);
  var climate=WorldLogicApi.environment(l,pos).flatMap(WorldLogicApi.Environment::regionalClimate);
  boolean compatible=climate.map(c->c.thermalIndex()>=p.minThermal()&&c.thermalIndex()<=p.maxThermal()&&c.moistureIndex()>=p.minMoisture()&&c.moistureIndex()<=p.maxMoisture()).orElse(false);
  boolean dry=l.getFluidState(pos).isEmpty()&&l.getBlockState(pos.below()).isFaceSturdy(l,pos.below(),net.minecraft.core.Direction.UP);
  return Optional.of(new Habitat(id,biome&&compatible&&dry,climate.isPresent(),!biome?"biome":!compatible?"climate":!dry?"substrate":"suitable"));
 }
 public static void position(MobSpawnEvent.PositionCheck e){
  if(!(e.getEntity() instanceof PathfinderMob m)||!(m.level() instanceof ServerLevel l)||!active(l))return;
  if(e.getSpawnType()!=MobSpawnType.NATURAL&&e.getSpawnType()!=MobSpawnType.CHUNK_GENERATION)return;
  var p=profile(m);if(p==null||p.biomes().isEmpty())return; // preserve native creature tables
  var h=habitat(l,m.blockPosition(),BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()));
  if(h.isPresent()&&h.get().climateKnown()&&!h.get().suitable())e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
 }
 static boolean nativeBirth(PathfinderMob m){return m.getType()==EntityType.COW||m.getType()==EntityType.SHEEP||m.getType()==EntityType.PIG||m.getType()==EntityType.CHICKEN||m.getType()==EntityType.WOLF||m.getType()==EntityType.FOX;}
 static boolean canReproduce(PathfinderMob m){return nativeBirth(m)||adapter(m)!=null;}
 static boolean fertile(PathfinderMob m,Profile p){
  return canReproduce(m)&&(!(m instanceof Animal a)||!a.isBaby()&&a.getAge()==0)&&!managed(m)&&m.isAlive()&&stage(m,p)==LifeStage.ADULT&&hunger(m)<35&&!FaunaInteractions.defeated(m,m.level().getGameTime())&&FaunaSocial.fatigue(m)<70&&m.getHealth()>=m.getMaxHealth()*.8&&m.getPersistentData().getLong(COOL)<=0&&m.getPersistentData().getLong(PREG)<=0&&m.getTarget()==null&&!Ecology.panicked(m,m.level().getGameTime());
 }
 static boolean seasonAllows(ServerLevel l,BlockPos pos){
  return WorldLogicApi.season(l,pos).map(s->s.kind()==WorldLogicApi.SeasonKind.SPRING||s.kind()==WorldLogicApi.SeasonKind.SUMMER).orElse(false);
 }
 static void elapse(CompoundTag n,String key,long amount){if(n.getLong(key)>0)n.putLong(key,Math.max(0,n.getLong(key)-amount));}
 static void init(PathfinderMob m,Profile p){
  var n=m.getPersistentData();
  if(!n.contains(AGE))n.putLong(AGE,age(m,p));
  if(!n.contains(LIFE)){long base=p.lifespanDays()*DAY;long delta=Math.floorMod(m.getUUID().getLeastSignificantBits(),Math.max(1,base/5))-base/10;n.putLong(LIFE,base+delta);}
  if(!n.contains(HOME))n.putLong(HOME,m.blockPosition().asLong());
 }
 static BlockPos home(PathfinderMob m){return m.getPersistentData().contains(HOME)?BlockPos.of(m.getPersistentData().getLong(HOME)):m.blockPosition();}
 static void moveHome(PathfinderMob m,BlockPos pos){m.getPersistentData().putLong(HOME,pos.asLong());}
 public static void tick(EntityTickEvent.Post e){
  if(!(e.getEntity() instanceof PathfinderMob m)||!(m.level() instanceof ServerLevel l)||!active(l)||!m.isAlive())return;
  var p=profile(m);if(p==null)return;
  if(Math.floorMod(m.tickCount+m.getId(),20)==0){FaunaSocial.restTick(m);FaunaInteractions.tick(m,l);}
  // A hunting target may become invalid after acquisition (feeding, growth, excessive distance).
  if(Math.floorMod(m.tickCount+m.getId(),40)==0&&m.getTarget()!=null&&m.getLastHurtByMob()!=m.getTarget()&&!FaunaInteractions.defending(m,m.getTarget())&&p.prey().contains(FaunaBehavior.id(m.getTarget()))&&!canHunt(m,m.getTarget()))m.setTarget(null);
  if(Math.floorMod(m.tickCount+m.getId(),200)!=0)return;
  init(m,p);FaunaSocial.tick(m);var n=m.getPersistentData();n.putLong(AGE,Math.min(life(m,p)+DAY,age(m,p)+200));elapse(n,COOL,200);
  // Farm animals retain AnimalCare as the sole hunger writer during passive feeding.
  if(!(m instanceof Animal a&&AnimalCare.farm(a))){
   int need=hunger(m);
   boolean grazing=need>=20&&FaunaBehavior.groundFood(m,l,m.getOnPos())&&FaunaForage.graze(l,m.getOnPos(),BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()));
   n.putInt("worldlogic_hunger",Math.max(0,Math.min(100,need+(grazing?-5:1))));
  }
  if(n.getBoolean("worldlogic_fauna_wild_birth")&&m instanceof AgeableMob a&&a.isBaby()){
   long remaining=Math.max(0,p.maturityDays()*DAY-age(m,p));
   a.setAge((int)-Math.min(Integer.MAX_VALUE,remaining));
  }
  var adapter=adapter(m);var stage=stage(m,p);
  if(adapter!=null&&APPLIED.get(m)!=stage){adapter.applyStage(m,stage);APPLIED.put(m,stage);}
  // Old age is limited to wild individuals. No hunger damage, no managed death.
  if(age(m,p)>=life(m,p)&&!managed(m)){m.kill();return;}
  if(!canReproduce(m))return;
  if(managed(m)){n.remove(PREG);n.remove(MATE);return;}
  long pregnancy=n.getLong(PREG);
  if(pregnancy>0){elapse(n,PREG,200);if(n.getLong(PREG)==0){if(!birth(l,m,p))n.putLong(PREG,200);else n.remove(MATE);}return;}
  if(Math.floorMod(m.tickCount+m.getId(),1200)!=0||!fertile(m,p)||!seasonAllows(l,m.blockPosition()))return;
  var nearby=l.getEntitiesOfClass(PathfinderMob.class,m.getBoundingBox().inflate(12,5,12),b->b.isAlive()&&b.getType()==m.getType());
  if(nearby.size()>=p.groupLimit())return;
  if(FaunaSocial.sex(m)!=Sex.FEMALE)return;
  PathfinderMob selected=null;double best=Double.NEGATIVE_INFINITY;
  for(PathfinderMob mate:nearby){
   if(!FaunaSocial.compatible(m,mate)||!fertile(mate,p)||!m.hasLineOfSight(mate)||!FaunaSocial.acceptsBond(m,mate)||!FaunaSocial.acceptsBond(mate,m))continue;
   double score=FaunaSocial.rank(mate)-m.distanceTo(mate)*2+(FaunaSocial.relation(m,FaunaSocial.BOND).filter(mate.getUUID()::equals).isPresent()?50:0);
   if(score>best){selected=mate;best=score;}
  }
  if(selected!=null){
   n.putUUID(MATE,selected.getUUID());n.putLong(PREG,p.gestationDays()*DAY);n.putLong(COOL,p.birthIntervalDays()*DAY);selected.getPersistentData().putLong(COOL,p.birthIntervalDays()*DAY);
   // Seasonal association, not universal lifelong monogamy.
   if(p.social()==Social.FAMILY)FaunaSocial.bond(m,selected,Math.max(p.gestationDays(),p.birthIntervalDays())*DAY);
  }
 }
 static boolean birth(ServerLevel l,PathfinderMob parent,Profile p){
  if(!parent.isAlive()||managed(parent)||hunger(parent)>65||!l.hasChunkAt(parent.blockPosition())||!canReproduce(parent))return false;
  if(l.getEntitiesOfClass(PathfinderMob.class,parent.getBoundingBox().inflate(12,5,12),a->a.getType()==parent.getType()&&a.isAlive()).size()>=p.groupLimit())return false;
  var n=parent.getPersistentData();var found=n.hasUUID(MATE)?l.getEntity(n.getUUID(MATE)):null;
  Optional<PathfinderMob> mate=found instanceof PathfinderMob m&&m.getType()==parent.getType()&&m.isAlive()?Optional.of(m):Optional.empty();
  PathfinderMob child;var adapter=adapter(parent);
  if(adapter!=null)child=adapter.offspring(l,parent,mate);
  else if(parent instanceof Animal a)child=a.getBreedOffspring(l,mate.filter(AgeableMob.class::isInstance).map(AgeableMob.class::cast).orElse(a));
  else return false;
  if(child==null||child==parent||mate.filter(m->m==child).isPresent()||child.getType()!=parent.getType()||child.level()!=l||child.isAddedToLevel())return false;
  child.moveTo(parent.getX()+1.8,parent.getY(),parent.getZ()+.8,0,0);
  if(child instanceof AgeableMob a)a.setAge((int)-(p.maturityDays()*DAY));
  child.getPersistentData().putUUID(FaunaBehavior.PARENT,parent.getUUID());if(n.hasUUID(MATE))child.getPersistentData().putUUID(FaunaSocial.SIRE,n.getUUID(MATE));child.getPersistentData().putLong(AGE,0);child.getPersistentData().putBoolean("worldlogic_fauna_wild_birth",true);
  if(adapter!=null)adapter.applyStage(child,LifeStage.JUVENILE);
  // Search a few real nearby free birth sites; one blocked offset is not a permanent failure.
  int[][] offsets={{2,0},{-2,0},{0,2},{0,-2},{2,2},{-2,-2}};
  for(int[] off:offsets){
   child.moveTo(parent.getX()+off[0],parent.getY(),parent.getZ()+off[1],0,0);
   var pos=child.blockPosition();
   if(!l.hasChunkAt(pos)||!l.noCollision(child)||!l.getFluidState(pos).isEmpty()||!l.getBlockState(pos.below()).isFaceSturdy(l,pos.below(),net.minecraft.core.Direction.UP))continue;
   if(!l.getEntitiesOfClass(LivingEntity.class,child.getBoundingBox(),e->e.isAlive()).isEmpty())continue;
   return l.addFreshEntity(child);
  }
  return false;
 }
 static void installGoals(PathfinderMob m){
  var p=profile(m);if(p==null)return;
  FaunaBehavior.install(m);
  FaunaInteractions.install(m);
  if(p.biomes().isEmpty()||FaunaInteractions.settings(m).packHunting())return;
  if(!p.prey().isEmpty())((MobGoalsAccess)m).worldlogic$targets().addGoal(3,new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<LivingEntity>(m,LivingEntity.class,20,true,false,e->canHunt(m,e)){
   @Override public boolean canUse(){return hunger(m)>=45&&!managed(m)&&super.canUse();}
   @Override public boolean canContinueToUse(){return m.getTarget()!=null&&canHunt(m,m.getTarget())&&super.canContinueToUse();}
  });
 }
 static boolean canHunt(PathfinderMob m,LivingEntity prey){
  var p=profile(m);return p!=null&&!managed(m)&&m.isAlive()&&stage(m,p)!=LifeStage.JUVENILE&&hunger(m)>=45&&prey.isAlive()&&p.prey().contains(BuiltInRegistries.ENTITY_TYPE.getKey(prey.getType()))&&m.distanceToSqr(prey)<=24*24;
 }
 public static void kill(LivingDeathEvent e){
  if(e.isCanceled()||!(e.getSource().getEntity() instanceof PathfinderMob m)||!(m.level() instanceof ServerLevel l)||!active(l)||managed(m))return;
  var p=profile(m);if(p!=null&&p.prey().contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType()))&&!FaunaInteractions.defending(m,e.getEntity()))FaunaInteractions.feedKill(m,e.getEntity(),l);
 }
 public static boolean suppressTarget(Mob m,LivingEntity target){
  if(!(m instanceof PathfinderMob a)||target==null||!(m.level() instanceof ServerLevel l)||!active(l)||managed(a))return false;
  var p=profile(a);if(p==null||p.prey().isEmpty()||a.getLastHurtByMob()==target||FaunaInteractions.defending(a,target))return false;
  var listed=p.prey().contains(BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()));
  return listed?(!canHunt(a,target)||FaunaInteractions.settings(a).packHunting()&&!FaunaInteractions.hunting(a,target)):target instanceof Animal;
 }
 static int trust(PathfinderMob m,UUID observer){
  if(observer==null)return 0;
  for(Tag t:m.getPersistentData().getList(TRUST,Tag.TAG_COMPOUND)){var c=(CompoundTag)t;if(c.hasUUID("player")&&c.getUUID("player").equals(observer))return Math.max(0,Math.min(100,c.getInt("value")));}
  return 0;
 }
 static boolean changeTrust(PathfinderMob m,UUID observer,long now,int delta,boolean cooldown){
  var list=m.getPersistentData().getList(TRUST,Tag.TAG_COMPOUND);CompoundTag entry=null;
  for(Tag t:list){var c=(CompoundTag)t;if(c.hasUUID("player")&&c.getUUID("player").equals(observer)){entry=c;break;}}
  if(entry==null){if(delta<=0||list.size()>=8)return false;entry=new CompoundTag();entry.putUUID("player",observer);list.add(entry);}
  if(cooldown&&entry.contains("last")&&now-entry.getLong("last")<200)return false;
  entry.putInt("value",Math.max(0,Math.min(100,entry.getInt("value")+delta)));if(cooldown)entry.putLong("last",now);m.getPersistentData().put(TRUST,list);return true;
 }
 public static void interact(PlayerInteractEvent.EntityInteract e){
  if(e.isCanceled()||!(e.getTarget() instanceof PathfinderMob m)||!(m.level() instanceof ServerLevel l)||!active(l)||!e.getEntity().isShiftKeyDown()||!Survival.active(e.getEntity()))return;
  var p=profile(m);if(p==null||!p.taming())return;Player player=e.getEntity();
  if(e.getItemStack().isEmpty()){player.displayClientMessage(Component.translatable("message.worldlogic.fauna_trust",trust(m,player.getUUID())),true);return;}
  if(!p.food().contains(BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem()))||m.distanceToSqr(player)>16||!m.hasLineOfSight(player)||m.getTarget()!=null||FaunaInteractions.guarding(m))return;
  if(trust(m,player.getUUID())>=100&&hunger(m)==0){
   e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);return;
  }
  if(!changeTrust(m,player.getUUID(),l.getGameTime(),8,true)){
   // A refused trust offering must not fall through to a vanilla feeding/breeding action.
   e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);return;
  }
  e.getItemStack().shrink(1);feed(m,35);
  // Trust offering alone is not domestication. A leash, name, actual vanilla breeding or explicit ownership remains the boundary.
  if(m instanceof Animal a&&AnimalCare.farm(a)&&trust(m,player.getUUID())>=100)WildHerds.markManaged(a);
  player.displayClientMessage(Component.translatable("message.worldlogic.fauna_trust",trust(m,player.getUUID())),true);
  e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
 }
 public static void hurt(LivingIncomingDamageEvent e){
  if(!e.isCanceled()&&e.getEntity() instanceof PathfinderMob m&&m.level() instanceof ServerLevel l&&active(l)&&profile(m)!=null&&e.getSource().getEntity() instanceof Player p)changeTrust(m,p.getUUID(),l.getGameTime(),-20,false);
 }
}
