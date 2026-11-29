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
  var states=List.of(new AnimationSync.State(7,uuid,dim,true,id,token,20,5,45),new AnimationSync.State(7,uuid,dim,false,null,null,0,0,0));
  for(var state:states){var buffer=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),l.registryAccess());try{AnimationSync.CODEC.encode(buffer,state);require(AnimationSync.CODEC.decode(buffer).equals(state)&&buffer.readableBytes()==0,"wire state roundtrip");}finally{buffer.release();}}
  var cow=net.minecraft.world.entity.EntityType.COW.create(l);require(cow!=null,"playback entity");
  var pos=l.getSharedSpawnPos();cow.moveTo(pos.getX()+.5,pos.getY()+2,pos.getZ()+.5,0,0);
  try{
   require(l.addFreshEntity(cow),"playback fixture insertion");
   var api=WorldLogicCapabilities.find(WorldLogicAnimations.KEY,0).orElseThrow();
   var first=api.play(cow,id,20,80).orElseThrow();
   require(api.play(cow,id,10,80).isEmpty(),"lower priority rejected");
   var next=api.play(cow,id,30,40).orElseThrow();
   require(!api.stop(cow,first)&&api.playback(cow).orElseThrow().token().equals(next),"stale token cannot cancel current action");
   require(api.stop(cow,next)&&api.playback(cow).isEmpty(),"current token cancellation");
  }finally{cow.discard();}
 }
 static void verify(){
  var api=WorldLogicCapabilities.find(WorldLogicAnimations.KEY,2).orElseThrow();
  var clip=api.clip(ResourceLocation.fromNamespaceAndPath("worldlogic","animal/forage")).orElseThrow();
  var playerWalk=AnimationRuntime.clip(ResourceLocation.fromNamespaceAndPath("worldlogic","player/walk")).orElseThrow();
  var playerRun=AnimationRuntime.clip(ResourceLocation.fromNamespaceAndPath("worldlogic","player/run")).orElseThrow();
  for(var motion:List.of(playerWalk,playerRun)){
   require(motion.loop()&&motion.tracks().stream().map(Track::bone).collect(java.util.stream.Collectors.toSet()).containsAll(Set.of("body","head","left_arm","right_arm","main_hand","off_hand")),"player locomotion rig coverage");
   require(motion.tracks().stream().allMatch(t->t.frames().getFirst().pose().equals(t.frames().getLast().pose())),"seamless player locomotion loops");
  }
  var walkArm=playerWalk.tracks().stream().filter(t->t.bone().equals("left_arm")).findFirst().orElseThrow();
  var walkBody=playerWalk.tracks().stream().filter(t->t.bone().equals("body")).findFirst().orElseThrow();
  var runArm=playerRun.tracks().stream().filter(t->t.bone().equals("left_arm")).findFirst().orElseThrow();
  require(walkArm.frames().stream().anyMatch(f->Math.abs(f.pose().rx())>=.13f)&&walkBody.frames().stream().anyMatch(f->Math.abs(f.pose().y())>=.4f),"visible walk secondary motion");
  require(runArm.frames().stream().anyMatch(f->Math.abs(f.pose().rx())>=.27f),"visible run secondary motion");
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
  var motion=new LocomotionProfile(custom,Optional.of(custom),.45f,.85f);api.registerLocomotion(species,motion);api.registerLocomotion(species,motion);
  require(api.locomotion(species).orElseThrow().equals(motion)&&api.locomotion(ResourceLocation.withDefaultNamespace("cow")).isEmpty(),"locomotion opt-in and vanilla fallback");
  require(WorldLogicAnimations.locomotionWeights(motion,0).total()==0&&WorldLogicAnimations.locomotionWeights(motion,1).run()==1&&WorldLogicAnimations.locomotionWeights(motion,.65f).walk()>0&&WorldLogicAnimations.locomotionWeights(motion,.65f).run()>0,"smooth walk/run blending");
  require(WorldLogicAnimations.locomotionPhase(Float.NaN)==0&&WorldLogicAnimations.locomotionPhase(-1)>=0&&WorldLogicAnimations.locomotionPhase(20)<1,"bounded motion phase");
  denied=false;try{api.registerLocomotion(species,new LocomotionProfile(action,Optional.empty(),.45f,.85f));}catch(IllegalArgumentException ex){denied=true;}require(denied,"non-loop locomotion rejected");
  require(clip.loop()&&clip.time(33)==1&&clip.weight(0,10)==0&&clip.weight(10,0)==0,"loop/fades");
  var a=new Pose(0,0,0,0,0,0,0,0,0);var b=new Pose(0,0,0,1,0,0,0,0,0);
  var t=new Track("head",List.of(new Keyframe(0,a,Curve.LINEAR),new Keyframe(10,b,Curve.LINEAR)));
  require(Math.abs(t.sample(5).rx()-.5f)<.00001&&t.sample(15).equals(b),"interpolation/clamp");
  boolean rejected=false;try{new Keyframe(Float.NaN,a,Curve.LINEAR);}catch(IllegalArgumentException ex){rejected=true;}require(rejected,"NaN rejection");
  rejected=false;try{new Track("head",List.of(new Keyframe(0,a,Curve.LINEAR),new Keyframe(0,b,Curve.LINEAR)));}catch(IllegalArgumentException ex){rejected=true;}require(rejected,"duplicate keyframe");
  var json=AnimationJson.parse(new java.io.StringReader("{\"length_ticks\":20,\"tracks\":{\"head\":[{\"tick\":0},{\"tick\":20,\"rotation\":[1,0,0]}]}}"));
  require(json.lengthTicks()==20&&Math.abs(json.tracks().getFirst().sample(10).rx()-.5f)<.00001,"original JSON clip");
 }
}
