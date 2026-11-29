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
  var api=WorldLogicCapabilities.find(WorldLogicAnimations.KEY,0).orElseThrow();
  var clip=api.clip(ResourceLocation.fromNamespaceAndPath("worldlogic","animal/forage")).orElseThrow();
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
