package dev.minemods.aquaculture;
import dev.minemods.worldlogic.api.WorldLogicAnimations;
import dev.minemods.worldlogic.api.WorldLogicAnimations.*;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import java.util.*;

final class AquaSpearMotion {
 private AquaSpearMotion(){}
 enum Action { ROAST, LOAD, UNLOAD, THROW }
 static Contract engine(){return WorldLogicCapabilities.find(WorldLogicAnimations.KEY,1).orElseThrow(()->new IllegalStateException("Core animation v1 rev1 required"));}
 static ResourceLocation id(Action a,InteractionHand h,HumanoidArm arm){return ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"spear/"+a.name().toLowerCase(Locale.ROOT)+"/"+(h==InteractionHand.MAIN_HAND?"main":"off")+"_"+(arm==HumanoidArm.RIGHT?"right":"left"));}
 static int duration(Action a){return switch(a){case ROAST->300;case LOAD,UNLOAD->18;case THROW->16;};}
 private static Keyframe k(float t,Pose p){return new Keyframe(t,p,Curve.SMOOTH);}
 private static Pose p(float x,float y,float z,float rx,float ry,float rz){return new Pose(x,y,z,rx,ry,rz,0,0,0);}
 private static Track track(String bone,Keyframe... f){return new Track(bone,List.of(f));}
 private static Track arm(String bone,float side,Action a){
  return switch(a){
   case ROAST->track(bone,k(0,p(0,0,0,-.92f,0,-side*.12f)),k(12,p(0,0,0,-.96f,0,-side*.15f)),k(24,p(0,0,0,-.90f,0,-side*.10f)),k(36,p(0,0,0,-.96f,0,-side*.15f)),k(48,p(0,0,0,-.92f,0,-side*.12f)));
   case LOAD->track(bone,k(0,Pose.ZERO),k(3,p(0,0,0,-.12f,0,-side*.03f)),k(7,p(0,0,0,-.22f,0,-side*.06f)),k(11,p(0,0,0,-.12f,0,-side*.03f)),k(15,Pose.ZERO),k(18,Pose.ZERO));
   case UNLOAD->track(bone,k(0,Pose.ZERO),k(3,p(0,0,0,-.10f,0,-side*.04f)),k(7,p(0,0,0,-.20f,0,-side*.07f)),k(11,p(0,0,0,-.04f,0,side*.02f)),k(15,p(0,0,0,.03f,0,side*.01f)),k(18,Pose.ZERO));
   case THROW->track(bone,k(0,p(0,0,0,-.08f,0,side*.02f)),k(3,p(0,0,0,-.52f,0,side*.10f)),k(6,p(0,0,0,.32f,0,-side*.08f)),k(10,p(0,0,0,.16f,0,-side*.04f)),k(13,p(0,0,0,.04f,0,0)),k(16,Pose.ZERO));
  };
 }
 private static Track body(float side,Action a){
  return switch(a){
   case ROAST->track("body",k(0,Pose.ZERO),k(12,p(0,0,0,.025f,0,side*.015f)),k(24,p(0,0,0,.035f,0,0)),k(36,p(0,0,0,.025f,0,-side*.015f)),k(48,Pose.ZERO));
   case LOAD->track("body",k(0,Pose.ZERO),k(5,p(0,0,0,.03f,0,side*.025f)),k(9,p(0,0,0,.055f,0,side*.045f)),k(13,p(0,0,0,.025f,0,side*.015f)),k(18,Pose.ZERO));
   case UNLOAD->track("body",k(0,Pose.ZERO),k(5,p(0,0,0,-.02f,0,-side*.02f)),k(9,p(0,0,0,-.045f,0,-side*.04f)),k(13,p(0,0,0,-.02f,0,-side*.01f)),k(18,Pose.ZERO));
   case THROW->track("body",k(0,p(0,0,0,-.04f,0,side*.025f)),k(3,p(0,0,0,-.12f,0,side*.07f)),k(6,p(0,0,0,.08f,0,-side*.06f)),k(10,p(0,0,0,.04f,0,-side*.02f)),k(13,p(0,0,0,.015f,0,0)),k(16,Pose.ZERO));
  };
 }
 private static Track head(float side,Action a){
  return switch(a){
   case ROAST->track("head",k(0,Pose.ZERO),k(12,p(0,0,0,-.015f,0,-side*.01f)),k(24,p(0,0,0,-.02f,0,0)),k(36,p(0,0,0,-.015f,0,side*.01f)),k(48,Pose.ZERO));
   case LOAD->track("head",k(0,Pose.ZERO),k(5,p(0,0,0,-.05f,0,-side*.02f)),k(10,p(0,0,0,-.07f,0,-side*.03f)),k(14,p(0,0,0,-.025f,0,0)),k(18,Pose.ZERO));
   case UNLOAD->track("head",k(0,Pose.ZERO),k(5,p(0,0,0,.025f,0,side*.02f)),k(10,p(0,0,0,.04f,0,side*.03f)),k(14,p(0,0,0,.02f,0,0)),k(18,Pose.ZERO));
   case THROW->track("head",k(0,p(0,0,0,.02f,0,-side*.02f)),k(3,p(0,0,0,.06f,0,-side*.04f)),k(6,p(0,0,0,-.04f,0,side*.04f)),k(10,p(0,0,0,-.02f,0,side*.02f)),k(13,Pose.ZERO),k(16,Pose.ZERO));
  };
 }
 private static Clip make(Action a,InteractionHand hand,HumanoidArm arm){
  float side=arm==HumanoidArm.RIGHT?1:-1;
  String handBone=hand==InteractionHand.MAIN_HAND?"main_hand":"off_hand";
  String otherHand=hand==InteractionHand.MAIN_HAND?"off_hand":"main_hand";
  String armBone=side>0?"right_arm":"left_arm",otherArm=side>0?"left_arm":"right_arm";
  var tracks=new ArrayList<Track>();tracks.add(arm(armBone,side,a));tracks.add(body(side,a));tracks.add(head(side,a));
  switch(a){
   case ROAST->tracks.add(track(handBone,k(0,p(0,0,0,.025f,0,side*.025f)),k(12,p(-side*.65f,1.1f,-.8f,.10f,side*.025f,side*.07f)),k(24,p(0,1.7f,-.3f,.04f,0,side*.02f)),k(36,p(side*.65f,1.1f,.4f,-.04f,-side*.025f,-side*.07f)),k(48,p(0,0,0,.025f,0,side*.025f))));
   case LOAD->{
    tracks.add(track(handBone,k(0,Pose.ZERO),k(4,p(0,0,-.12f,.025f,0,side*.02f)),k(9,p(0,0,-.10f,.015f,0,side*.015f)),k(14,Pose.ZERO),k(18,Pose.ZERO)));
    tracks.add(track(otherHand,k(0,Pose.ZERO),k(3,p(-side*1.1f,-.35f,-.9f,.12f,0,-side*.10f)),k(7,p(-side*2.1f,-.1f,-1.7f,.24f,side*.06f,-side*.16f)),k(10,p(-side*1.4f,.12f,-1.0f,.10f,0,-side*.08f)),k(14,p(-side*.35f,.05f,-.3f,.03f,0,-side*.02f)),k(18,Pose.ZERO)));
    tracks.add(arm(otherArm,-side,a));
   }
   case UNLOAD->{
    tracks.add(track(handBone,k(0,Pose.ZERO),k(4,p(0,0,-.12f,.02f,0,side*.02f)),k(8,p(0,0,-.08f,.01f,0,side*.01f)),k(18,Pose.ZERO)));
    tracks.add(track(otherHand,k(0,Pose.ZERO),k(3,p(-side*1.0f,-.25f,-.8f,.10f,0,-side*.08f)),k(7,p(-side*1.9f,.05f,-1.6f,.22f,side*.05f,-side*.14f)),k(11,p(-side*1.3f,.3f,1.1f,.12f,0,-side*.08f)),k(14,p(-side*.6f,.2f,1.8f,.05f,0,-side*.03f)),k(18,Pose.ZERO)));
    tracks.add(arm(otherArm,-side,a));
   }
   case THROW->tracks.add(track(handBone,k(0,p(0,0,.2f,-.08f,0,side*.02f)),k(3,p(0,0,.8f,-.35f,0,side*.08f)),k(6,p(0,-.3f,-2.1f,.48f,0,-side*.08f)),k(10,p(0,-.15f,-1.0f,.24f,0,-side*.04f)),k(13,p(0,0,-.2f,.05f,0,0)),k(16,Pose.ZERO)));
  }
  boolean loop=a==Action.ROAST;return new Clip(loop?48:duration(a),loop,loop?5:3,loop?5:4,tracks);
 }
 static void register(){var e=engine();for(var a:Action.values())for(var h:InteractionHand.values())for(var arm:HumanoidArm.values())e.registerClip(id(a,h,arm),make(a,h,arm));}
 static void play(Player player,Action action,InteractionHand hand){if(player.level().isClientSide)return;var arm=hand==InteractionHand.MAIN_HAND?player.getMainArm():player.getMainArm().getOpposite();engine().play(player,id(action,hand,arm),40,duration(action));}
 static void stopRoast(Player player){if(player.level().isClientSide)return;var e=engine();e.playback(player).filter(a->a.clip().getNamespace().equals(Aquaculture.ID)&&a.clip().getPath().startsWith("spear/roast/")).ifPresent(a->e.stop(player,a.token()));}
 static void ensureRoast(Player player,InteractionHand hand){if(player.level().isClientSide)return;var arm=hand==InteractionHand.MAIN_HAND?player.getMainArm():player.getMainArm().getOpposite();var wanted=id(Action.ROAST,hand,arm);if(engine().playback(player).filter(a->a.clip().equals(wanted)).isEmpty())engine().play(player,wanted,40,duration(Action.ROAST));}
 static void verify(){var e=engine();for(var a:Action.values())for(var h:InteractionHand.values())for(var arm:HumanoidArm.values()){var c=e.clip(id(a,h,arm)).orElseThrow();boolean loop=a==Action.ROAST;if(c.loop()!=loop||c.lengthTicks()!=(loop?48:duration(a)))throw new IllegalStateException("spear clip duration "+a);for(var t:c.tracks()){if(loop&&(t.frames().getLast().tick()!=c.lengthTicks()||!t.frames().getFirst().pose().equals(t.frames().getLast().pose())))throw new IllegalStateException("non-seamless roast "+a);if(!loop&&(!t.sample(0).equals(Pose.ZERO)||!t.sample(c.lengthTicks()).equals(Pose.ZERO)))throw new IllegalStateException("unbalanced action "+a);}}}
}
