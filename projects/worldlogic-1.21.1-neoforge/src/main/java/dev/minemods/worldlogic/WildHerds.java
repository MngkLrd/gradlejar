package dev.minemods.worldlogic;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import dev.minemods.worldlogic.mixin.MobGoalsAccess;

/** One normal MOVE goal, not an unconditional navigation tick.
 * Initial land-animal cohort only. No added entities, artificial births or hunger damage. */
public final class WildHerds {
 private WildHerds(){}
 private static final String MANAGED="worldlogic_herd_managed";
 private static final Set<PathfinderMob> INSTALLED=Collections.newSetFromMap(new WeakHashMap<>());
 record Profile(double radius,double spacing,double speed,int interval){}
 static Profile profile(EntityType<?> t){
  if(t==EntityType.COW)return new Profile(22,6,1.05,65);
  if(t==EntityType.SHEEP)return new Profile(20,5,1.08,60);
  if(t==EntityType.PIG)return new Profile(16,5,1.02,80);
  if(t==EntityType.CHICKEN)return new Profile(12,4,1.0,75);
  if(t==EntityType.WOLF)return new Profile(24,7,1.04,80);
  var custom=FaunaRuntime.profile(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(t)).orElse(null);
  if(custom!=null&&!custom.biomes().isEmpty()&&custom.social()!=dev.minemods.worldlogic.api.WorldLogicFauna.Social.SOLITARY)return new Profile(20,5,1.05,70);
  return null;
 }
 static void markManaged(Animal a){if(profile(a.getType())!=null&&!a.level().isClientSide)a.getPersistentData().putBoolean(MANAGED,true);}
 static boolean managed(PathfinderMob a){return FaunaRuntime.managed(a);}
 static boolean eligible(PathfinderMob a){
  return Rules.on("wild_herds")&&a.level() instanceof ServerLevel l&&l.dimension().equals(Level.OVERWORLD)
   &&profile(a.getType())!=null&&a.isAlive()&&FaunaRuntime.stage(a,FaunaRuntime.profile(a))!=dev.minemods.worldlogic.api.WorldLogicFauna.LifeStage.JUVENILE
   &&!managed(a)&&!a.isInWater()&&!a.isInLava()&&!a.isOnFire()&&a.getTarget()==null&&!Ecology.panicked(a,l.getGameTime());
 }
 public static void join(EntityJoinLevelEvent e){
  if(!(e.getLevel() instanceof ServerLevel l)||!l.dimension().equals(Level.OVERWORLD)||!NaturalWaterGeneration.enabled(l.getChunkSource().getGenerator())||!(e.getEntity() instanceof PathfinderMob a)||FaunaRuntime.profile(a)==null||!INSTALLED.add(a))return;
  // Priority 4: vanilla panic/breed/tempt precede this; baby follow is unaffected.
  if(profile(a.getType())!=null)((MobGoalsAccess)a).worldlogic$goals().addGoal(4,new HerdGoal(a));
  FaunaRuntime.installGoals(a);
 }
 static PathfinderMob leader(PathfinderMob a,List<? extends PathfinderMob> nearby){
  PathfinderMob best=a;double radius=profile(a.getType()).radius();
  for(PathfinderMob other:nearby){
   if(other==a||other.getType()!=a.getType()||other.level()!=a.level()||!eligible(other)||other.distanceToSqr(a)>radius*radius)continue;
   double rank=FaunaSocial.rank(other),current=FaunaSocial.rank(best);
   if(rank>current||rank==current&&other.getUUID().compareTo(best.getUUID())<0)best=other;
  }
  return best;
 }
 static boolean follow(PathfinderMob a,PathfinderMob leader){
  var p=profile(a.getType());
  if(a==leader||p==null||!eligible(a)||!eligible(leader)||a.getType()!=leader.getType()||a.level()!=leader.level())return false;
  double d=a.distanceToSqr(leader);
  return d>p.spacing()*p.spacing()&&d<=p.radius()*p.radius();
 }
 static boolean loaded(ServerLevel l,Vec3 v){
  return l.hasChunkAt(BlockPos.containing(v));
 }
 static final class HerdGoal extends Goal{
  final PathfinderMob a;final Profile p;long next=-1,until;PathfinderMob following;Vec3 destination;
  HerdGoal(PathfinderMob a){this.a=a;p=profile(a.getType());setFlags(EnumSet.of(Flag.MOVE));}
  @Override public boolean canUse(){
   if(!(a.level() instanceof ServerLevel l))return false;
   if(a instanceof Animal animal&&(a.isLeashed()||a.hasCustomName()||a.isPersistenceRequired()))markManaged(animal);
   if(!eligible(a))return false;
   var scores=FaunaBehavior.scores(a,l,0,0,false);
   // Rest and hunger goals have the same MOVE flag. High needs take precedence.
   if(scores.rest()>55)return false;
   long now=l.getGameTime();if(next<0){next=now+a.getRandom().nextInt(40);return false;}if(now<next)return false;next=now+p.interval()+a.getRandom().nextInt(30);
   // Limit to a local, already loaded, same-species neighbourhood.
   var nearby=l.getEntitiesOfClass(PathfinderMob.class,a.getBoundingBox().inflate(p.radius(),5,p.radius()),b->b!=a&&b.getType()==a.getType()&&eligible(b));
   if(nearby.isEmpty())return false;
   following=leader(a,nearby);
   var bond=FaunaSocial.relation(a,FaunaSocial.BOND);
   if(bond.isPresent())for(var other:nearby)if(other.getUUID().equals(bond.get())&&a.distanceToSqr(other)<=p.radius()*p.radius()){following=other;break;}
   if(following!=a){
    var utility=FaunaBehavior.scores(a,l,a.distanceTo(following),0,bond.isPresent());
    if(utility.food()>Math.max(35,utility.social())&&FaunaBehavior.settings(a).groundForaging()&&FaunaBehavior.groundFood(a,l,a.getOnPos()))return false;
    if(!follow(a,following)){destination=null;return true;}
    destination=following.position();
   }else{
    // Leader may guide a hungry group to new pasture when nearby grass is depleted.
    // Leaders feed/rest in place, or walk to a nearby natural land target.
    // Hungry animals prefer grass; the existing AnimalCare tick owns satiety.
    if(a.getRandom().nextInt(FaunaRuntime.hunger(a)<40?3:5)==0){following=null;return false;}
    Vec3 best=null;
    for(int i=0;i<3;i++){
     Vec3 v=LandRandomPos.getPos(a,10,4);
     if(v==null||!loaded(l,v))continue;
     if(FaunaRuntime.home(a).distSqr(BlockPos.containing(v))>FaunaBehavior.settings(a).territoryRadius()*FaunaBehavior.settings(a).territoryRadius()){
      // Relocate a home range only after sustained hunger, not every random walk.
      if(FaunaRuntime.hunger(a)<65)continue;
      FaunaRuntime.moveHome(a,a.blockPosition());
     }
     BlockPos q=BlockPos.containing(v);
     if(!l.getFluidState(q).isEmpty())continue;
     if(best==null)best=v;
     if(FaunaRuntime.hunger(a)<40||FaunaBehavior.groundFood(a,l,q.below())){best=v;break;}
    }
    destination=best;following=null;
   }
   return destination!=null&&loaded(l,destination);
  }
  @Override public void start(){
   FaunaBehavior.mode(a,dev.minemods.worldlogic.api.WorldLogicFauna.Mode.HERD);
   until=a.level().getGameTime()+(destination==null?40:100);
   if(destination!=null)a.getNavigation().moveTo(destination.x,destination.y,destination.z,p.speed());else a.getNavigation().stop();
  }
  @Override public boolean canContinueToUse(){
   return eligible(a)&&a.level() instanceof ServerLevel l&&FaunaBehavior.scores(a,l,0,0,false).rest()<=65&&a.level().getGameTime()<until
     &&(destination==null?following!=null&&eligible(following)&&a.distanceToSqr(following)<=p.spacing()*p.spacing():!a.getNavigation().isDone()&&(following==null||follow(a,following)));
  }
  @Override public void tick(){if(destination!=null&&following!=null&&a.tickCount%20==0&&eligible(following)&&a.level() instanceof ServerLevel l&&loaded(l,following.position()))a.getNavigation().moveTo(following,p.speed());}
  @Override public void stop(){a.getNavigation().stop();following=null;destination=null;FaunaBehavior.stopMode(a,dev.minemods.worldlogic.api.WorldLogicFauna.Mode.HERD);}
 }
}
