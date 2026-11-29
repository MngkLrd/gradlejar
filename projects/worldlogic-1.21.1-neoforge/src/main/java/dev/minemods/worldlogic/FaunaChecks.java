package dev.minemods.worldlogic;
import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.resources.ResourceLocation;
import dev.minemods.worldlogic.api.WorldLogicFauna;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;
final class FaunaChecks{
 private static void require(boolean b,String s){if(!b)throw new IllegalStateException("fauna: "+s);}
 private static void verifyLive(ServerLevel l,WorldLogicFauna.Profile profile){
  var a=EntityType.COW.create(l);var b=EntityType.COW.create(l);require(a!=null&&b!=null,"live herd entities");
  var origin=new net.minecraft.core.BlockPos(2,111,6);var saved=new java.util.LinkedHashMap<net.minecraft.core.BlockPos,net.minecraft.world.level.block.state.BlockState>();
  var created=new java.util.ArrayList<net.minecraft.world.entity.PathfinderMob>();
  try{
   for(int x=1;x<=14;x++)for(int z=3;z<=10;z++)for(int y=110;y<=113;y++){
    var pos=new net.minecraft.core.BlockPos(x,y,z);saved.put(pos,l.getBlockState(pos));l.setBlock(pos,y==110?net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState():net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2|16);
   }
   a.setUUID(new UUID(20,2));b.setUUID(new UUID(20,1));a.moveTo(2.5,111,6.5,0,0);b.moveTo(11.5,111,6.5,0,0);a.setOnGround(true);b.setOnGround(true);
   require(l.addFreshEntity(a)&&l.addFreshEntity(b),"live herd insertion");
   var goal=new WildHerds.HerdGoal(a);goal.next=0;
   long oldTime=l.getDayTime();try{l.setDayTime(6000);require(goal.canUse()&&goal.following==b,"actual loaded group leader selection");}finally{l.setDayTime(oldTime);}goal.start();
   require(!a.getNavigation().isDone(),"actual navigable follower path");goal.stop();
   require(FaunaRuntime.birth(l,a,profile),"actual live offspring spawn");
   var children=l.getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class,a.getBoundingBox().inflate(3),c->c!=a&&c!=b&&c.isBaby()&&c.getPersistentData().getBoolean("worldlogic_fauna_wild_birth"));
   created.addAll(children);require(children.size()==1&&FaunaRuntime.age(children.getFirst(),profile)==0,"one actual juvenile");
   require(FaunaSocial.relation(children.getFirst(),FaunaBehavior.PARENT).orElseThrow().equals(a.getUUID()),"actual parent identity");
   require(FaunaInteractions.ownChild(a,children.getFirst())&&!FaunaInteractions.ownChild(b,children.getFirst()),"only actual parent protects offspring");
  }finally{a.discard();b.discard();created.forEach(net.minecraft.world.entity.Entity::discard);saved.forEach((pos,state)->l.setBlock(pos,state,2|16));}
 }
 static void verify(ServerLevel l,Animal a,Animal b){
  FaunaPopulation.verify(l);FaunaForage.verify(l);FaunaResources.verify(l);
  require(FaunaDecision.evaluate(90,10,false,.5,0,0,false,false).best(true,true,false,false)==FaunaDecision.Need.FOOD,"urgent hunger beats rest");
  require(FaunaDecision.evaluate(10,95,true,.5,0,0,false,false).best(true,true,false,false)==FaunaDecision.Need.REST,"rest debt beats food");
  require(FaunaDecision.evaluate(95,95,true,.5,0,0,false,false).best(false,true,false,false)==FaunaDecision.Need.REST,"unavailable food excluded");
  a.getPersistentData().putBoolean(FaunaSocial.SEX,true);b.getPersistentData().putBoolean(FaunaSocial.SEX,false);
  require(FaunaSocial.compatible(a,b),"opposite sex");
  b.getPersistentData().putBoolean(FaunaSocial.SEX,true);require(!FaunaSocial.compatible(a,b),"same sex rejected");b.getPersistentData().putBoolean(FaunaSocial.SEX,false);
  b.getPersistentData().putUUID(FaunaBehavior.PARENT,a.getUUID());require(!FaunaSocial.compatible(a,b),"parent mating rejected");b.getPersistentData().remove(FaunaBehavior.PARENT);
  FaunaSocial.bond(a,b,600);require(FaunaSocial.relation(a,FaunaSocial.BOND).orElseThrow().equals(b.getUUID()),"reciprocal seasonal association");
  var api=WorldLogicCapabilities.find(WorldLogicFauna.KEY,0).orElseThrow();
  var p=api.profile(ResourceLocation.withDefaultNamespace("cow")).orElseThrow();
  require(api.profile(ResourceLocation.withDefaultNamespace("cod")).isEmpty(),"aquatic owner excluded");
  FaunaRuntime.init(a,p);var initial=api.snapshot(a,null).orElseThrow();
  require(initial.stage()==WorldLogicFauna.LifeStage.ADULT&&initial.nativeReproduction(),"existing adult migration");
  require(FaunaRuntime.fertile(a,p),"healthy wild adult");
  a.getPersistentData().putInt("worldlogic_hunger",85);require(!FaunaRuntime.fertile(a,p),"hungry animal fertility gate");
  FaunaRuntime.feed(a,65);require(FaunaRuntime.hunger(a)==20,"same hunger authority");
  a.getPersistentData().putLong(FaunaRuntime.PREG,500);FaunaRuntime.elapse(a.getPersistentData(),FaunaRuntime.PREG,200);
  require(api.snapshot(a,null).orElseThrow().pregnancyTicks()==300,"persisted tick gestation");
  var observer=new UUID(10,11);var stranger=new UUID(10,12);
  require(FaunaRuntime.changeTrust(a,observer,1000,8,true)&&!FaunaRuntime.changeTrust(a,observer,1100,8,true),"interaction cooldown");
  require(api.snapshot(a,observer).orElseThrow().trust()==8&&api.snapshot(a,stranger).orElseThrow().trust()==0,"per-player trust");
  require(FaunaRuntime.changeTrust(a,observer,1200,100,true)&&FaunaRuntime.trust(a,observer)==100,"bounded trust");
  FaunaRuntime.changeTrust(a,observer,1200,-20,false);require(FaunaRuntime.trust(a,observer)==80,"aggression lowers trust");
  a.getPersistentData().putLong(FaunaRuntime.AGE,FaunaRuntime.life(a,p));
  require(api.snapshot(a,observer).orElseThrow().stage()==WorldLogicFauna.LifeStage.OLD&&!FaunaRuntime.fertile(a,p),"old age fertility gate");
  var wolf=EntityType.WOLF.create(l);require(wolf!=null,"wolf fixture");wolf.setPos(b.getX(),b.getY(),b.getZ());
  var sheep=EntityType.SHEEP.create(l);require(sheep!=null,"sheep fixture");sheep.setPos(b.getX()+3,b.getY(),b.getZ());
  require(!FaunaRuntime.canHunt(wolf,sheep),"sated predator");
  wolf.getPersistentData().putInt("worldlogic_hunger",60);require(FaunaRuntime.canHunt(wolf,sheep),"hungry explicit prey");
  require(!FaunaRuntime.canHunt(wolf,a),"unlisted prey");
  require(FaunaInteractions.settings(wolf).packHunting()&&!FaunaInteractions.settings(a).packHunting(),"species specific pack opt-in");
  require(FaunaRuntime.canReproduce(wolf),"wild wolf native lifecycle");
  var bull1=EntityType.COW.create(l);var bull2=EntityType.COW.create(l);require(bull1!=null&&bull2!=null,"rival fixtures");
  bull1.getPersistentData().putBoolean(FaunaSocial.SEX,false);bull2.getPersistentData().putBoolean(FaunaSocial.SEX,false);
  require(FaunaInteractions.rivalEligible(bull1,bull2,l.getGameTime()),"adult male rivalry");
  require(FaunaInteractions.winner(bull1,bull2)==FaunaInteractions.winner(bull2,bull1),"deterministic contest winner");
  bull1.setPos(a.getX(),a.getY(),a.getZ());bull2.setPos(a.getX()+3,a.getY(),a.getZ());
  require(FaunaInteractions.settings(bull1).rivalry(),"cattle ritual rivalry opted in");
  require(!FaunaInteractions.settings(wolf).rivalry(),"wolves do not use cattle contests");
  bull2.getPersistentData().putBoolean(FaunaSocial.SEX,true);require(!FaunaInteractions.rivalEligible(bull1,bull2,l.getGameTime()),"no rivalry with female");
  for(int count=1;count<=8;count++)require(java.util.Arrays.stream(FaunaInteractions.shares(65,count)).sum()==65,"one finite kill credit");
  var i=api.interactions(wolf).orElseThrow();require(i.huntTarget().isEmpty()&&i.profile().maxPack()==4,"actual interaction snapshot");
  a.getPersistentData().putLong(FaunaInteractions.DEFEAT,l.getGameTime()+100);require(FaunaInteractions.defeated(a,l.getGameTime())&&!FaunaInteractions.defeated(a,l.getGameTime()+100),"persisted surrender cooldown");
  require(!FaunaBehavior.settings(wolf).groundForaging()&&FaunaBehavior.settings(a).groundForaging(),"species-specific ground diet");
  var fox=EntityType.FOX.create(l);require(fox!=null&&!FaunaBehavior.settings(fox).groundForaging()&&FaunaBehavior.settings(fox).activity()==WorldLogicFauna.Activity.NIGHT,"fox cannot graze");
  var behavior=api.behavior(a).orElseThrow();require(behavior.profile().groundForaging(),"behavior API reflects authoritative settings");
  FaunaBehavior.remember(a,wolf.position(),l.getGameTime(),100);require(FaunaBehavior.frightened(a,l.getGameTime())&&!FaunaBehavior.frightened(a,l.getGameTime()+100),"bounded danger memory");
  require(api.habitat(l,new net.minecraft.core.BlockPos(29000000,80,29000000),ResourceLocation.withDefaultNamespace("cow")).isEmpty(),"no force-loaded habitat lookup");
  var unknown=api.population(l,new net.minecraft.core.BlockPos(29000000,80,29000000),ResourceLocation.withDefaultNamespace("cow")).orElseThrow();
  require(!unknown.fullyLoaded()&&unknown.wild()==-1&&unknown.managed()==-1,"unknown population is not zero");
  verifyLive(l,p);
  org.slf4j.LoggerFactory.getLogger("WorldLogic").info("WORLDLOGIC_FAUNA_CHECKS_PASSED");
 }
}
