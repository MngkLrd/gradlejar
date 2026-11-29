package dev.minemods.worldlogic;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import dev.minemods.worldlogic.api.WorldLogicFauna.*;
import dev.minemods.worldlogic.mixin.MobGoalsAccess;

/** Bounded perception and mutually exclusive vanilla MOVE goals. */
public final class FaunaBehavior {
 private FaunaBehavior(){}
 static final String PARENT="worldlogic_fauna_parent";
 private static final Map<ResourceLocation,BehaviorProfile> SETTINGS=new ConcurrentHashMap<>();
 private static final Map<PathfinderMob,Memory> MEMORY=new WeakHashMap<>();
 private static final class Memory{Vec3 threat;long until,nextSense;Mode mode=Mode.IDLE;}
 private static Memory mem(PathfinderMob m){return MEMORY.computeIfAbsent(m,k->new Memory());}
 static ResourceLocation id(Entity e){return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());}
 public static void register(ResourceLocation species,BehaviorProfile p){
  if(species.getNamespace().equals("minecraft")||species.getNamespace().equals("worldlogic")||FaunaRuntime.profile(species).isEmpty())throw new IllegalArgumentException("Addon registered species required");
  if(SETTINGS.putIfAbsent(species,Objects.requireNonNull(p))!=null)throw new IllegalArgumentException("Duplicate behavior profile "+species);
 }
 static BehaviorProfile settings(PathfinderMob m){
  var custom=SETTINGS.get(id(m));if(custom!=null)return custom;
  var p=FaunaRuntime.profile(m);
  boolean ground=m.getType()==EntityType.COW||m.getType()==EntityType.SHEEP||m.getType()==EntityType.PIG||m.getType()==EntityType.CHICKEN||p.diet()==Diet.HERBIVORE;
  return new BehaviorProfile(m.getType()==EntityType.FOX?Activity.NIGHT:m.getType()==EntityType.WOLF?Activity.ANY:Activity.DAY,ground,p.diet()==Diet.HERBIVORE,p.social()==Social.SOLITARY?48:64,14);
 }
 static boolean groundFood(PathfinderMob m,ServerLevel l,BlockPos ground){return settings(m).groundForaging()&&FaunaForage.available(l,ground,id(m))>0;}
 static boolean resting(PathfinderMob m,ServerLevel l){
  long t=Math.floorMod(l.getDayTime(),24000L);boolean night=t>=13000&&t<23000;
  var p=settings(m);return FaunaRuntime.hunger(m)<55&&(p.activity()==Activity.DAY&&night||p.activity()==Activity.NIGHT&&!night);
 }
 static boolean valid(PathfinderMob m){return m.level() instanceof ServerLevel l&&FaunaRuntime.active(l)&&FaunaRuntime.profile(m)!=null&&m.isAlive()&&!FaunaRuntime.managed(m)&&!m.isInWater()&&!m.isInLava()&&!m.isOnFire()&&m.getTarget()==null;}
 static boolean visibleThreat(PathfinderMob prey,PathfinderMob other){
  var p=FaunaRuntime.profile(other);
  return other!=prey&&other.isAlive()&&p!=null&&!FaunaRuntime.managed(other)&&p.prey().contains(id(prey))&&prey.hasLineOfSight(other)&&(other.getTarget()==prey||other.distanceToSqr(prey)<=36||FaunaRuntime.hunger(other)>=45);
 }
 static void remember(PathfinderMob m,Vec3 pos,long now,int ticks){var s=mem(m);s.threat=pos;s.until=Math.max(s.until,now+ticks);Ecology.panic(m,s.until);}
 static boolean frightened(PathfinderMob m,long now){var s=MEMORY.get(m);return s!=null&&s.threat!=null&&s.until>now;}
 static void alarm(PathfinderMob source,Vec3 threat,ServerLevel l){
  if(!Rules.on("herd_panic"))return;
  long now=l.getGameTime();remember(source,threat,now,120);
  if(FaunaRuntime.profile(source).social()==Social.SOLITARY)return;
  int n=0;for(var other:l.getEntitiesOfClass(PathfinderMob.class,source.getBoundingBox().inflate(10,4,10),a->a!=source&&a.isAlive()&&a.getType()==source.getType()&&!FaunaRuntime.managed(a))){
   if(n++>=16)break;if(other.distanceToSqr(source)<=36||other.hasLineOfSight(source))remember(other,threat,now,80);
  }
 }
 static void sense(PathfinderMob m,ServerLevel l){
  var s=mem(m);long now=l.getGameTime();if(now<s.nextSense)return;s.nextSense=now+40+m.getRandom().nextInt(30);
  double radius=settings(m).perceptionRadius(),best=radius*radius;Vec3 point=null;int n=0;
  for(var other:l.getEntitiesOfClass(PathfinderMob.class,m.getBoundingBox().inflate(radius,5,radius),a->a!=m&&a.isAlive()&&FaunaRuntime.profile(a)!=null)){
   if(++n>24)break;double d=m.distanceToSqr(other);if(d<best&&visibleThreat(m,other)){best=d;point=other.position();}
  }
  if(settings(m).fearPlayers())for(Player p:l.players()){
   if(p.isCreative()||p.isSpectator()||FaunaRuntime.trust(m,p.getUUID())>=60)continue;
   double d=m.distanceToSqr(p),range=(p.isShiftKeyDown()?3:7)*(.75+FaunaSocial.caution(m)*.65);if(d<best&&d<range*range&&m.hasLineOfSight(p)){best=d;point=p.position();}
  }
  if(point!=null){if(!frightened(m,now)){remember(m,point,now,100);alarm(m,point,l);}else remember(m,point,now,100);}
 }
 static void install(PathfinderMob m){var goals=((MobGoalsAccess)m).worldlogic$goals();goals.addGoal(1,new EscapeGoal(m));goals.addGoal(3,new ParentGoal(m));goals.addGoal(4,new RoutineGoal(m));}
 public static Optional<BehaviorSnapshot> snapshot(PathfinderMob m){
  if(!(m.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||FaunaRuntime.profile(m)==null)return Optional.empty();
  var s=MEMORY.get(m);var tag=m.getPersistentData();
  Mode mode=m.getTarget()!=null?(FaunaInteractions.defending(m,m.getTarget())?Mode.GUARD:Mode.ENGAGED):s==null?Mode.IDLE:s.mode;
  return Optional.of(new BehaviorSnapshot(mode,s==null?0:Math.max(0,s.until-l.getGameTime()),tag.hasUUID(PARENT)?Optional.of(tag.getUUID(PARENT)):Optional.empty(),FaunaRuntime.home(m),settings(m)));
 }
 static Mode currentMode(PathfinderMob m){var s=MEMORY.get(m);return s==null?Mode.IDLE:s.mode;}
 static void mode(PathfinderMob m,Mode mode){mem(m).mode=mode;}
 static FaunaDecision.Scores scores(PathfinderMob m,ServerLevel l,double groupDistance,double homeDistance,boolean bonded){
  long t=Math.floorMod(l.getDayTime(),24000L);boolean night=t>=13000&&t<23000;var activity=settings(m).activity();
  boolean off=activity==Activity.DAY&&night||activity==Activity.NIGHT&&!night;
  return FaunaDecision.evaluate(FaunaRuntime.hunger(m),FaunaSocial.fatigue(m),off,FaunaSocial.caution(m),groupDistance,homeDistance,bonded,FaunaRuntime.stage(m,FaunaRuntime.profile(m))==LifeStage.JUVENILE);
 }
 static void stopMode(PathfinderMob m,Mode mode){if(mem(m).mode==mode)mem(m).mode=Mode.IDLE;}
 static final class EscapeGoal extends Goal{
  final PathfinderMob m;Vec3 destination;long next,until;
  EscapeGoal(PathfinderMob m){this.m=m;setFlags(EnumSet.of(Flag.MOVE));}
  @Override public boolean canUse(){
   if(!valid(m)||!(m.level() instanceof ServerLevel l))return false;sense(m,l);if(FaunaInteractions.guarding(m)&&FaunaRuntime.hunger(m)<80&&m.getHealth()>m.getMaxHealth()*.6)return false;long now=l.getGameTime();if(now<next||!frightened(m,now))return false;next=now+20;
   destination=LandRandomPos.getPosAway(m,12,5,mem(m).threat);
   return destination!=null&&WildHerds.loaded(l,destination)&&destination.distanceToSqr(mem(m).threat)>m.position().distanceToSqr(mem(m).threat);
  }
  @Override public void start(){until=m.level().getGameTime()+80;mode(m,Mode.FLEE);m.getNavigation().moveTo(destination.x,destination.y,destination.z,1.30);}
  @Override public boolean canContinueToUse(){return valid(m)&&frightened(m,m.level().getGameTime())&&m.level().getGameTime()<until&&!m.getNavigation().isDone();}
  @Override public void stop(){m.getNavigation().stop();destination=null;stopMode(m,Mode.FLEE);}
 }
 static final class ParentGoal extends Goal{
  final PathfinderMob m;PathfinderMob parent;long next,until;
  ParentGoal(PathfinderMob m){this.m=m;setFlags(EnumSet.of(Flag.MOVE));}
  @Override public boolean canUse(){
   if(!valid(m)||!(m.level() instanceof ServerLevel l)||frightened(m,l.getGameTime())||FaunaRuntime.stage(m,FaunaRuntime.profile(m))!=LifeStage.JUVENILE)return false;
   long now=l.getGameTime();if(now<next)return false;next=now+40;var tag=m.getPersistentData();if(!tag.hasUUID(PARENT))return false;
   var found=l.getEntity(tag.getUUID(PARENT));if(!(found instanceof PathfinderMob a)||!a.isAlive()||a.getType()!=m.getType())return false;
   double d=m.distanceToSqr(a);if(d<=9||d>1024)return false;parent=a;return true;
  }
  @Override public void start(){until=m.level().getGameTime()+100;mode(m,Mode.FOLLOW_PARENT);m.getNavigation().moveTo(parent,1.12);}
  @Override public boolean canContinueToUse(){return valid(m)&&parent!=null&&parent.isAlive()&&parent.level()==m.level()&&m.level().getGameTime()<until&&!frightened(m,m.level().getGameTime())&&m.distanceToSqr(parent)>9&&m.distanceToSqr(parent)<=1024&&!m.getNavigation().isDone();}
  @Override public void tick(){if(m.tickCount%20==0&&parent!=null&&m.level() instanceof ServerLevel l&&WildHerds.loaded(l,parent.position()))m.getNavigation().moveTo(parent,1.12);}
  @Override public void stop(){m.getNavigation().stop();parent=null;stopMode(m,Mode.FOLLOW_PARENT);}
 }
 static boolean edible(PathfinderMob m,ItemEntity item){return FaunaResources.available(m,item)&&(FaunaRuntime.profile(m).food().contains(BuiltInRegistries.ITEM.getKey(item.getItem().getItem()))||FaunaResources.scavengeEligible(m,item));}
 static boolean consume(PathfinderMob m,ItemEntity item){
  if(!(m.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!l.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||!valid(m)||FaunaRuntime.hunger(m)<35||!edible(m,item)||m.distanceToSqr(item)>2.25||!m.hasLineOfSight(item)||!FaunaResources.claim(m,item))return false;
  try{var stack=item.getItem().copy();stack.shrink(1);if(stack.isEmpty())item.discard();else item.setItem(stack);FaunaRuntime.feed(m,30);return true;}finally{FaunaResources.release(m,item);}
 }
 static final class RoutineGoal extends Goal{
  final PathfinderMob m;ItemEntity food;Vec3 dest;BlockPos shelteredSite;Mode chosen=Mode.IDLE;long next,until;
  RoutineGoal(PathfinderMob m){this.m=m;setFlags(EnumSet.of(Flag.MOVE));}
  @Override public boolean canUse(){
   if(!valid(m)||!(m.level() instanceof ServerLevel l)||frightened(m,l.getGameTime())||FaunaInteractions.guarding(m))return false;long now=l.getGameTime();if(now<next)return false;next=now+80+m.getRandom().nextInt(40);
   food=null;dest=null;shelteredSite=null;chosen=Mode.IDLE;var p=settings(m);int hunger=FaunaRuntime.hunger(m);
   double excess=Math.max(0,Math.sqrt(FaunaRuntime.home(m).distSqr(m.blockPosition()))-p.territoryRadius());
   var utility=scores(m,l,0,excess,false);
   var possible=new java.util.EnumMap<FaunaDecision.Need,Vec3>(FaunaDecision.Need.class);
   // Search only if the need is meaningful; memory is validated on every reuse.
   if(hunger>=40){
    if(l.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)){
     double best=100;int n=0;for(var item:l.getEntitiesOfClass(ItemEntity.class,m.getBoundingBox().inflate(10,4,10),i->edible(m,i))){
      if(n++>=12)break;double d=m.distanceToSqr(item);if(d<best&&m.hasLineOfSight(item)){best=d;food=item;}
     }
     if(food!=null&&WildHerds.loaded(l,food.position()))possible.put(FaunaDecision.Need.FOOD,food.position());else food=null;
    }
    if(food==null&&p.groundForaging()){
     if(groundFood(m,l,m.getOnPos()))possible.put(FaunaDecision.Need.FOOD,m.position());
     else{
      var memory=FaunaSocial.memory(m,FaunaSocial.PASTURE);
      if(memory.isPresent()&&memory.get().distSqr(m.blockPosition())<=24*24&&groundFood(m,l,memory.get().below()))possible.put(FaunaDecision.Need.FOOD,Vec3.atBottomCenterOf(memory.get()));
      else for(int i=0;i<5;i++){Vec3 v=LandRandomPos.getPos(m,12,4);if(v!=null&&WildHerds.loaded(l,v)&&groundFood(m,l,BlockPos.containing(v).below())){possible.put(FaunaDecision.Need.FOOD,v);break;}}
     }
    }
   }
   if(utility.rest()>20){
    Vec3 shelter=m.position();var memory=FaunaSocial.memory(m,FaunaSocial.SHELTER);
    var policy=FaunaResources.shelter(m);
    if(policy!=null){
     if(FaunaResources.shelterSite(m,m.blockPosition()))shelteredSite=m.blockPosition();
     else if(memory.isPresent()&&FaunaResources.reachableShelter(m,memory.get()))shelteredSite=memory.get();
     else for(int i=0;i<5;i++){Vec3 v=LandRandomPos.getPos(m,policy.searchRadius(),3);if(v!=null&&FaunaResources.reachableShelter(m,BlockPos.containing(v))){shelteredSite=BlockPos.containing(v);break;}}
     if(shelteredSite!=null)shelter=Vec3.atBottomCenterOf(shelteredSite);
    }else if(memory.isPresent()&&memory.get().distSqr(m.blockPosition())<=24*24&&l.hasChunkAt(memory.get())&&!l.canSeeSky(memory.get())&&l.getFluidState(memory.get()).isEmpty())shelter=Vec3.atBottomCenterOf(memory.get());
    else if(l.canSeeSky(m.blockPosition()))for(int i=0;i<3;i++){Vec3 v=LandRandomPos.getPos(m,8,3);if(v!=null&&WildHerds.loaded(l,v)&&!l.canSeeSky(BlockPos.containing(v))){shelter=v;break;}}
    possible.put(FaunaDecision.Need.REST,shelter);
   }
   if(excess>0&&FaunaRuntime.profile(m).social()==Social.SOLITARY){Vec3 home=Vec3.atBottomCenterOf(FaunaRuntime.home(m));if(WildHerds.loaded(l,home))possible.put(FaunaDecision.Need.HOME,home);}
   var need=utility.best(possible.containsKey(FaunaDecision.Need.FOOD),possible.containsKey(FaunaDecision.Need.REST),false,possible.containsKey(FaunaDecision.Need.HOME));
   chosen=switch(need){case FOOD->Mode.FORAGE;case REST->Mode.REST;case HOME->Mode.TERRITORY;default->Mode.IDLE;};
   if(chosen!=Mode.FORAGE)food=null;
   else if(food!=null&&!FaunaResources.claim(m,food)){food=null;chosen=Mode.IDLE;return false;}
   if(chosen!=Mode.REST)shelteredSite=null;
   dest=possible.get(need);if(dest!=null&&dest.distanceToSqr(m.position())<1)dest=null;
   return chosen!=Mode.IDLE;
  }
  @Override public void start(){mode(m,chosen);until=m.level().getGameTime()+(chosen==Mode.REST?160:100);if(dest!=null)m.getNavigation().moveTo(dest.x,dest.y,dest.z,.95);else m.getNavigation().stop();}
  @Override public boolean canContinueToUse(){return valid(m)&&!frightened(m,m.level().getGameTime())&&m.level().getGameTime()<until&&(food==null||edible(m,food)&&FaunaResources.claim(m,food))&&(shelteredSite==null||FaunaResources.shelterSite(m,shelteredSite))&&(chosen!=Mode.REST||FaunaRuntime.hunger(m)<85&&scores(m,(ServerLevel)m.level(),0,0,false).rest()>12)&&(chosen!=Mode.FORAGE||FaunaRuntime.hunger(m)>=35);}
  @Override public void tick(){
   if(food!=null&&consume(m,food)){food=null;until=m.level().getGameTime();return;}
   if(m.tickCount%20==0&&m.level() instanceof ServerLevel l&&m.getNavigation().isDone()){
    if(chosen==Mode.REST&&(FaunaResources.shelter(m)!=null?FaunaResources.shelterSite(m,m.blockPosition()):!l.canSeeSky(m.blockPosition())))FaunaSocial.remember(m,FaunaSocial.SHELTER,m.blockPosition());
    if(chosen==Mode.FORAGE&&food==null){
     if(groundFood(m,l,m.getOnPos()))FaunaSocial.remember(m,FaunaSocial.PASTURE,m.blockPosition());
     else until=l.getGameTime(); // depleted or obstructed: reevaluate rather than stand on exhausted pasture
    }
   }
  }
  @Override public void stop(){m.getNavigation().stop();if(food!=null)FaunaResources.release(m,food);food=null;dest=null;shelteredSite=null;stopMode(m,chosen);chosen=Mode.IDLE;}
 }
}
