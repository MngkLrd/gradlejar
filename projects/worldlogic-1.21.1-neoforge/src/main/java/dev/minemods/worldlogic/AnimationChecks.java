package dev.minemods.worldlogic;
import java.util.*;
import dev.minemods.worldlogic.api.WorldLogicAnimations;
import dev.minemods.worldlogic.api.WorldLogicAnimations.*;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;
import net.minecraft.resources.ResourceLocation;
final class AnimationChecks{
 static void require(boolean v,String s){if(!v)throw new IllegalStateException("animation: "+s);}
 static void verifyWorld(net.minecraft.server.level.ServerLevel l){
  var id=ResourceLocation.fromNamespaceAndPath("worldlogic","animal/forage");
  var uuid=new UUID(1,2);var token=new UUID(3,4);var dim=l.dimension().location();
  var channelA=ResourceLocation.fromNamespaceAndPath("worldlogic_qa","tool");var channelB=ResourceLocation.fromNamespaceAndPath("worldlogic_qa","injury");
  var states=List.of(new AnimationSync.State(7,uuid,dim,List.of(new AnimationSync.Wire(channelA,id,token,20,5,45),new AnimationSync.Wire(channelB,id,new UUID(5,6),30,2,18))),new AnimationSync.State(7,uuid,dim,List.of()));
  for(var state:states){var buffer=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),l.registryAccess());try{AnimationSync.CODEC.encode(buffer,state);require(AnimationSync.CODEC.decode(buffer).equals(state)&&buffer.readableBytes()==0,"wire state roundtrip");}finally{buffer.release();}}
  var cow=net.minecraft.world.entity.EntityType.COW.create(l);require(cow!=null,"playback entity");
  var pos=l.getSharedSpawnPos();cow.moveTo(pos.getX()+.5,pos.getY()+2,pos.getZ()+.5,0,0);
  try{
   require(l.addFreshEntity(cow),"playback fixture insertion");
   var api=WorldLogicCapabilities.find(WorldLogicAnimations.KEY,4).orElseThrow();
   var first=api.playLayer(cow,channelA,id,20,80).orElseThrow();
   require(api.playLayer(cow,channelA,id,10,80).isEmpty(),"lower priority rejected within a channel");
   var second=api.playLayer(cow,channelB,id,30,40).orElseThrow();
   require(api.playbacks(cow).size()==2&&api.playback(cow).orElseThrow().token().equals(second),"independent animation channels coexist and highest priority remains available");
   var next=api.playLayer(cow,channelA,id,25,40).orElseThrow();
   require(!api.stop(cow,first)&&api.playbacks(cow).size()==2,"stale token cannot cancel a replaced layer");
   require(api.stop(cow,next)&&api.playbacks(cow).size()==1,"stopping one channel preserves the other");
   require(api.stop(cow,second)&&api.playbacks(cow).isEmpty(),"all channel tokens can be cancelled independently");
   var legacy=api.play(cow,id,10,80).orElseThrow();
   require(api.playback(cow).orElseThrow().token().equals(legacy)&&api.stop(cow,legacy),"legacy single-channel play contract remains compatible");
   var many=new ArrayList<UUID>();for(int i=0;i<8;i++)many.add(api.playLayer(cow,ResourceLocation.fromNamespaceAndPath("worldlogic_qa","layer_"+i),id,1,80).orElseThrow());
   require(api.playbacks(cow).size()==8&&api.playLayer(cow,ResourceLocation.fromNamespaceAndPath("worldlogic_qa","overflow"),id,1,80).isEmpty(),"animation channel count is bounded at eight");
   for(var cleanupToken:many)require(api.stop(cow,cleanupToken),"bounded layer cleanup");
   // A resting visual is never eligible for an entity with motion, target or damage.
   cow.setOnGround(true);cow.getNavigation().stop();cow.setDeltaMovement(0,0,0);
   require(AnimationRuntime.stationaryRest(cow),"stationary ground rest");
   cow.setDeltaMovement(.12,0,0);require(!AnimationRuntime.stationaryRest(cow),"moving rest rejected");
   cow.setDeltaMovement(0,0,0);cow.setOnGround(false);require(!AnimationRuntime.stationaryRest(cow),"air rest rejected");
   cow.setOnGround(true);cow.hurtTime=5;require(!AnimationRuntime.stationaryRest(cow),"injured rest rejected");cow.hurtTime=0;
  }finally{cow.discard();}
 }
 static void verify(){
  require(PlayerAnimationMath.fadeIn(0,3)==0&&Math.abs(PlayerAnimationMath.fadeIn(1.5f,3)-.5f)<1e-6&&PlayerAnimationMath.fadeIn(3,3)==1,
   "smooth player action fade-in");
  require(PlayerAnimationMath.fadeOut(0,4)==1&&Math.abs(PlayerAnimationMath.fadeOut(2,4)-.5f)<1e-6&&PlayerAnimationMath.fadeOut(4,4)==0,
   "smooth player action fade-out");
  require(PlayerAnimationMath.charge(0,20)==0&&Math.abs(PlayerAnimationMath.charge(10,20)-.5f)<1e-6&&PlayerAnimationMath.charge(20,20)==1,
   "progressive bow, spear and crossbow charge curve");
  require(PlayerAnimationMath.fadeIn(Float.NaN,3)==0&&PlayerAnimationMath.fadeOut(Float.NaN,3)==0,
   "non-finite player transition guard");
  var api=WorldLogicCapabilities.find(WorldLogicAnimations.KEY,4).orElseThrow();
  var clip=api.clip(ResourceLocation.fromNamespaceAndPath("worldlogic","animal/forage")).orElseThrow();
  var playerWalk=AnimationRuntime.clip(ResourceLocation.fromNamespaceAndPath("worldlogic","player/walk")).orElseThrow();
  var playerRun=AnimationRuntime.clip(ResourceLocation.fromNamespaceAndPath("worldlogic","player/run")).orElseThrow();
   var playerIdle=AnimationRuntime.clip(ResourceLocation.fromNamespaceAndPath("worldlogic","player/idle")).orElseThrow();
   require(WorldLogicAnimations.API_REVISION==4&&WorldLogicCapabilities.find(WorldLogicAnimations.KEY,4).isPresent(),"animation capability revision 4");
  for(var motion:List.of(playerIdle,playerWalk,playerRun)){
   require(motion.loop()&&motion.tracks().stream().map(Track::bone).collect(java.util.stream.Collectors.toSet()).containsAll(Set.of("body","head","left_arm","right_arm","main_hand","off_hand")),"player idle/locomotion rig coverage");
   require(motion.tracks().stream().allMatch(t->t.frames().getFirst().pose().equals(t.frames().getLast().pose())),"seamless player idle/locomotion loops");
  }
  var idleBody=playerIdle.tracks().stream().filter(t->t.bone().equals("body")).findFirst().orElseThrow();
   require(idleBody.frames().size()>=5&&idleBody.frames().stream().anyMatch(f->f.curve()==Curve.CATMULL_ROM),"multi-phase cubic idle breathing");
   var spline=new Track("test",List.of(new Keyframe(0,new Pose(0,0,0,0,0,0,0,0,0),Curve.CATMULL_ROM),new Keyframe(2.5f,new Pose(0,0,0,1,0,0,0,0,0),Curve.CATMULL_ROM),new Keyframe(5,new Pose(0,0,0,0,0,0,0,0,0),Curve.CATMULL_ROM),new Keyframe(7.5f,new Pose(0,0,0,-1,0,0,0,0,0),Curve.CATMULL_ROM),new Keyframe(10,new Pose(0,0,0,0,0,0,0,0,0),Curve.CATMULL_ROM)));
   float nearStart=spline.sample(.01f,true).rx(),nearEnd=spline.sample(9.99f,true).rx();
   float startSlope=(spline.sample(.01f,true).rx()-spline.sample(0,true).rx())/.01f;
   float endSlope=(spline.sample(10,true).rx()-spline.sample(9.99f,true).rx())/.01f;
   require(Math.abs(nearStart-nearEnd)<.01f&&Math.abs(startSlope-endSlope)<.02f,"periodic cubic interpolation has a continuous loop seam");
   require(Math.abs(clip.weight(0,clip.lengthTicks()))<.00001&&Math.abs(clip.weight(clip.lengthTicks(),0))<.00001,"smooth action fade endpoints");
   var walkArm=playerWalk.tracks().stream().filter(t->t.bone().equals("left_arm")).findFirst().orElseThrow();
  var walkBody=playerWalk.tracks().stream().filter(t->t.bone().equals("body")).findFirst().orElseThrow();
  var runArm=playerRun.tracks().stream().filter(t->t.bone().equals("left_arm")).findFirst().orElseThrow();
  require(walkArm.frames().stream().anyMatch(f->Math.abs(f.pose().rx())>=.03f)&&walkBody.frames().stream().anyMatch(f->Math.abs(f.pose().y())>=.15f),"subtle continuous walk secondary motion");
  require(runArm.frames().stream().anyMatch(f->Math.abs(f.pose().rx())>=.06f),"subtle continuous run secondary motion");
  var species=ResourceLocation.fromNamespaceAndPath("worldlogic_qa","routine_fixture");
  var custom=ResourceLocation.fromNamespaceAndPath("worldlogic_qa","routine_loop");
  var action=ResourceLocation.fromNamespaceAndPath("worldlogic_qa","routine_action");
  require(api.routineClip(species,Routine.IDLE).isEmpty()||api.routineClip(species,Routine.IDLE).orElseThrow().equals(custom),"idle has no generic fallback");
  require(api.routineClip(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(net.minecraft.world.entity.EntityType.COW),Routine.FORAGE).orElseThrow().equals(ResourceLocation.fromNamespaceAndPath("worldlogic","animal/forage")),"vanilla fallback unchanged");
  api.registerClip(custom,clip);api.registerRoutine(species,Routine.IDLE,custom);api.registerRoutine(species,Routine.IDLE,custom);
  require(api.routineClip(species,Routine.IDLE).orElseThrow().equals(custom),"species routine override");
  api.registerClip(action,new Clip(clip.lengthTicks(),false,clip.fadeInTicks(),clip.fadeOutTicks(),clip.tracks()));
  boolean denied=false;try{api.registerRoutine(species,Routine.REST,action);}catch(IllegalArgumentException ex){denied=true;}require(denied,"non-loop routine rejected");
  denied=false;try{api.registerRoutine(ResourceLocation.fromNamespaceAndPath("minecraft","cow"),Routine.IDLE,custom);}catch(IllegalArgumentException ex){denied=true;}require(denied,"foreign namespace rejected");
  require(clip.loop()&&clip.time(33)==1&&clip.weight(0,10)==0&&clip.weight(10,0)==0,"loop/fades");
  var a=new Pose(0,0,0,0,0,0,0,0,0);var b=new Pose(0,0,0,1,0,0,0,0,0);
  var t=new Track("head",List.of(new Keyframe(0,a,Curve.LINEAR),new Keyframe(10,b,Curve.LINEAR)));
  require(Math.abs(t.sample(5).rx()-.5f)<.00001&&t.sample(15).equals(b),"interpolation/clamp");
  boolean rejected=false;try{new Keyframe(Float.NaN,a,Curve.LINEAR);}catch(IllegalArgumentException ex){rejected=true;}require(rejected,"NaN rejection");
  rejected=false;try{new Track("head",List.of(new Keyframe(0,a,Curve.LINEAR),new Keyframe(0,b,Curve.LINEAR)));}catch(IllegalArgumentException ex){rejected=true;}require(rejected,"duplicate keyframe");
  var json=AnimationJson.parse(new java.io.StringReader("{\"length_ticks\":20,\"tracks\":{\"head\":[{\"tick\":0},{\"tick\":20,\"rotation\":[1,0,0]}]}}"));
   require(json.lengthTicks()==20&&Math.abs(json.tracks().getFirst().sample(10).rx()-.5f)<.00001&&json.tracks().getFirst().blendMode()==BlendMode.ADDITIVE,"legacy JSON clip remains compatible");
   var layeredJson=AnimationJson.parse(new java.io.StringReader("{\"length_ticks\":10,\"tracks\":{\"body\":{\"blend\":\"override\",\"weight\":0.8,\"priority\":25,\"keyframes\":[{\"tick\":0},{\"tick\":10,\"rotation\":[0.2,0,0]}]}}}"));
   var layeredTrack=layeredJson.tracks().getFirst();
   require(layeredTrack.blendMode()==BlendMode.OVERRIDE&&Math.abs(layeredTrack.weight()-.8f)<.0001&&layeredTrack.priority()==25,"JSON track blend mask and priority metadata");
   var mixed=WorldLogicAnimations.mix(Pose.ZERO,List.of(new PoseLayer(new Pose(0,0,0,.2f,0,0,0,0,0),1,10,BlendMode.ADDITIVE),new PoseLayer(new Pose(0,0,0,.8f,0,0,0,0,0),.5f,20,BlendMode.OVERRIDE),new PoseLayer(new Pose(0,0,0,.1f,0,0,0,0,0),1,30,BlendMode.ADDITIVE)));
   require(Math.abs(mixed.rx()-.6f)<.0001,"ordered additive and override pose composition");
   var angleMid=new Pose(0,0,0,3.10f,0,0,0,0,0).lerp(new Pose(0,0,0,-3.10f,0,0,0,0,0),.5f);
   require(Math.abs(Math.abs(angleMid.rx())-(float)Math.PI)<.05f,"shortest-path angular interpolation");
    var cubicJson=AnimationJson.parse(new java.io.StringReader("{\"length_ticks\":10,\"loop\":true,\"tracks\":{\"body\":[{\"tick\":0,\"curve\":\"catmull_rom\"},{\"tick\":5},{\"tick\":10}]}}"));
   require(cubicJson.loop()&&cubicJson.tracks().getFirst().frames().getFirst().curve()==Curve.CATMULL_ROM,"cubic JSON curve parsing");
 }
}
