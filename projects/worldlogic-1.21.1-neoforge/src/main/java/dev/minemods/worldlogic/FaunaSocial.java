package dev.minemods.worldlogic;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import dev.minemods.worldlogic.api.WorldLogicFauna.*;

/** Persistent individual traits and seasonal bonds. No new entity IDs or duplicate age/hunger. */
public final class FaunaSocial{
 private FaunaSocial(){}
 static final String SEX="worldlogic_fauna_sex",BOND="worldlogic_fauna_bond",BOND_TIME="worldlogic_fauna_bond_ticks",SIRE="worldlogic_fauna_sire",REST="worldlogic_fauna_rest_debt",SHELTER="worldlogic_fauna_shelter",PASTURE="worldlogic_fauna_pasture";
 static Sex sex(PathfinderMob m){
  var n=m.getPersistentData();
  if(n.contains(SEX))return n.getBoolean(SEX)?Sex.FEMALE:Sex.MALE;
  // Legacy gestating entities are explicitly female, irrespective of UUID.
  return n.getLong(FaunaRuntime.PREG)>0||(m.getUUID().getLeastSignificantBits()&1L)==0?Sex.FEMALE:Sex.MALE;
 }
 static void init(PathfinderMob m){var n=m.getPersistentData();if(!n.contains(SEX))n.putBoolean(SEX,sex(m)==Sex.FEMALE);}
 static double caution(PathfinderMob m){return .2+Math.floorMod(m.getUUID().getMostSignificantBits(),601)/1000.0;}
 static double rank(PathfinderMob m){
  var p=FaunaRuntime.profile(m);if(p==null)return 0;
  // Stable maturity and temperament dominate election; momentary hunger does not oscillate the leader.
  double age=FaunaRuntime.age(m,p)/(double)(p.maturityDays()*FaunaRuntime.DAY);
  return Math.min(3,age)*20+(1-caution(m))*10;
 }
 static int fatigue(PathfinderMob m){return Math.max(0,Math.min(100,m.getPersistentData().getInt(REST)));}
 static void tick(PathfinderMob m){
  var n=m.getPersistentData();init(m);
  FaunaRuntime.elapse(n,BOND_TIME,200);if(n.getLong(BOND_TIME)<=0)n.remove(BOND);
 }
 // Fixed-point 0..1000 internal debt preserves short resting bouts instead of sampling one instant per 10s.
 static void restTick(PathfinderMob m){
  if(FaunaRuntime.managed(m))return;
  var n=m.getPersistentData();String key=REST+"_tenths";
  int value=n.contains(key)?n.getInt(key):fatigue(m)*10;
  boolean rest=FaunaBehavior.currentMode(m)==Mode.REST&&m.getNavigation().isDone()&&m.onGround();
  int change=rest?-8:m.getTarget()!=null||FaunaBehavior.currentMode(m)==Mode.FLEE?3:1;
  value=Math.max(0,Math.min(1000,value+change));n.putInt(key,value);n.putInt(REST,value/10);
 }
 static Optional<UUID> relation(PathfinderMob m,String key){var n=m.getPersistentData();return n.hasUUID(key)?Optional.of(n.getUUID(key)):Optional.empty();}
 static boolean related(PathfinderMob a,PathfinderMob b){
  if(a==b)return true;
  var ap=relation(a,FaunaBehavior.PARENT);var as=relation(a,SIRE);var bp=relation(b,FaunaBehavior.PARENT);var bs=relation(b,SIRE);
  return ap.filter(b.getUUID()::equals).isPresent()||as.filter(b.getUUID()::equals).isPresent()||bp.filter(a.getUUID()::equals).isPresent()||bs.filter(a.getUUID()::equals).isPresent()||
   ap.isPresent()&&(ap.equals(bp)||ap.equals(bs))||as.isPresent()&&(as.equals(bp)||as.equals(bs));
 }
 static boolean compatible(PathfinderMob a,PathfinderMob b){
  return a!=b&&a.getType()==b.getType()&&sex(a)!=sex(b)&&!related(a,b);
 }
 static void bond(PathfinderMob a,PathfinderMob b,long ticks){
  a.getPersistentData().putUUID(BOND,b.getUUID());b.getPersistentData().putUUID(BOND,a.getUUID());
  a.getPersistentData().putLong(BOND_TIME,ticks);b.getPersistentData().putLong(BOND_TIME,ticks);
 }
 static boolean acceptsBond(PathfinderMob a,PathfinderMob b){return relation(a,BOND).map(b.getUUID()::equals).orElse(true);}
 static Optional<BlockPos> memory(PathfinderMob m,String key){var n=m.getPersistentData();return n.contains(key)?Optional.of(BlockPos.of(n.getLong(key))):Optional.empty();}
 static void remember(PathfinderMob m,String key,BlockPos pos){m.getPersistentData().putLong(key,pos.asLong());}
 public static Optional<IndividualSnapshot> snapshot(PathfinderMob m){
  if(!(m.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||FaunaRuntime.profile(m)==null)return Optional.empty();
  return Optional.of(new IndividualSnapshot(sex(m),caution(m),rank(m),fatigue(m),relation(m,BOND),relation(m,SIRE),memory(m,SHELTER),memory(m,PASTURE)));
 }
}
