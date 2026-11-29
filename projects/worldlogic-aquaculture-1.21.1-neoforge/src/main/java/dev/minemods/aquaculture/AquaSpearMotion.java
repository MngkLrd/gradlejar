package dev.minemods.aquaculture;
import dev.minemods.worldlogic.api.WorldLogicAnimations;
import dev.minemods.worldlogic.api.WorldLogicAnimations.*;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import java.util.*;

/** Authored additive clips. Core owns time, priority, synchronization and scoped rendering. */
final class AquaSpearMotion {
 private AquaSpearMotion(){}
 enum Action { ROAST, LOAD, UNLOAD, THROW }
 static Contract engine(){return WorldLogicCapabilities.find(WorldLogicAnimations.KEY,1).orElseThrow(()->new IllegalStateException("Core animation v1 rev1 required"));}
 static ResourceLocation id(Action action,InteractionHand hand,HumanoidArm arm){
  return ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"spear/"+action.name().toLowerCase(Locale.ROOT)+"/"+(hand==InteractionHand.MAIN_HAND?"main":"off")+"_"+(arm==HumanoidArm.RIGHT?"right":"left"));
 }
 static int duration(Action a){return switch(a){case ROAST->300;case LOAD,UNLOAD->12;case THROW->10;};}
 private static Pose pose(float x,float y,float z,float rx,float ry,float rz){return new Pose(x,y,z,rx,ry,rz,0,0,0);}
 private static Keyframe frame(int t,Pose p){return new Keyframe(t,p,Curve.SMOOTH);}
 private static Track track(String bone,int length,Pose p,int attack,int release){
  return new Track(bone,List.of(frame(0,Pose.ZERO),frame(attack,p),frame(length-release,p),frame(length,Pose.ZERO)));
 }
 private static Clip make(Action a,InteractionHand hand,HumanoidArm arm){
  int n=duration(a);float side=arm==HumanoidArm.RIGHT?1:-1;
  String handBone=hand==InteractionHand.MAIN_HAND?"main_hand":"off_hand",otherHand=hand==InteractionHand.MAIN_HAND?"off_hand":"main_hand";
  String armBone=side>0?"right_arm":"left_arm",otherArm=side>0?"left_arm":"right_arm";
  var tracks=new ArrayList<Track>();
  switch(a){
   case ROAST -> {
    tracks.add(track(handBone,n,pose(-side*.65f,-2.2f,-4.5f,.28f,0,-side*.09f),8,8));
    tracks.add(track(armBone,n,pose(0,0,0,-.85f,0,-side*.07f),8,8));
   }
   case LOAD,UNLOAD -> {
    tracks.add(track(handBone,n,pose(-side*1.1f,-.5f,-1.7f,.13f,0,-side*.1f),4,4));
    tracks.add(track(otherHand,n,pose(side*2.7f,.7f,-3.3f,-.24f,side*.18f,side*.23f),4,4));
    tracks.add(track(armBone,n,pose(0,0,0,-.3f,0,-side*.08f),4,4));
    tracks.add(track(otherArm,n,pose(0,0,0,-.68f,side*.24f,side*.2f),4,4));
   }
   case THROW -> {
    tracks.add(track(handBone,n,pose(0,-1,-2,.2f,0,0),3,3));
    tracks.add(track(armBone,n,pose(0,0,0,-.38f,0,0),3,3));
   }
  }
  return new Clip(n,false,2,2,tracks);
 }
 static void register(){var e=engine();for(var a:Action.values())for(var h:InteractionHand.values())for(var arm:HumanoidArm.values())e.registerClip(id(a,h,arm),make(a,h,arm));}
 static void play(Player p,Action action,InteractionHand hand){
  if(p.level().isClientSide)return;
  var arm=hand==InteractionHand.MAIN_HAND?p.getMainArm():p.getMainArm().getOpposite();
  engine().play(p,id(action,hand,arm),40,duration(action));
 }
 static void stopRoast(Player p){
  if(p.level().isClientSide)return;var e=engine();
  e.playback(p).filter(a->a.clip().getNamespace().equals(Aquaculture.ID)&&a.clip().getPath().startsWith("spear/roast/")).ifPresent(a->e.stop(p,a.token()));
 }
 static void ensureRoast(Player p,InteractionHand hand){
  var e=engine();if(e.playback(p).isEmpty())play(p,Action.ROAST,hand);
 }
 static void verify(){
  for(var a:Action.values())for(var h:InteractionHand.values())for(var arm:HumanoidArm.values()){
   var c=engine().clip(id(a,h,arm)).orElseThrow();if(c.lengthTicks()!=duration(a)||c.tracks().stream().anyMatch(t->!t.sample(0).equals(Pose.ZERO)||!t.sample(c.lengthTicks()).equals(Pose.ZERO)))throw new IllegalStateException("spear clip "+a);
  }
 }
}
