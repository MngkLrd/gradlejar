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
 static void verify(ServerLevel l,Animal a,Animal b){
  FaunaPopulation.verify(l);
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
  require(api.habitat(l,new net.minecraft.core.BlockPos(29000000,80,29000000),ResourceLocation.withDefaultNamespace("cow")).isEmpty(),"no force-loaded habitat lookup");
  org.slf4j.LoggerFactory.getLogger("WorldLogic").info("WORLDLOGIC_FAUNA_CHECKS_PASSED");
 }
}
