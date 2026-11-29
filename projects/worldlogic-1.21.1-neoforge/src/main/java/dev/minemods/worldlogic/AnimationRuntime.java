package dev.minemods.worldlogic;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import dev.minemods.worldlogic.api.WorldLogicAnimations.*;
import static dev.minemods.worldlogic.api.WorldLogicAnimations.Pose.ZERO;

/** Visual state only. No gameplay timing, durability, AI or damage changes. */
public final class AnimationRuntime{
 private AnimationRuntime(){}
 private static final Map<ResourceLocation,Clip> CLIPS=new ConcurrentHashMap<>();
 private record RoutineKey(ResourceLocation species,Routine routine){}
 private static final Map<RoutineKey,ResourceLocation> ROUTINES=new ConcurrentHashMap<>();
 private static final Map<ResourceLocation,LocomotionProfile> LOCOMOTION=new ConcurrentHashMap<>();
 private static final Map<LivingEntity,Action> ACTIVE=new WeakHashMap<>();
 record Action(ResourceLocation id,UUID token,int priority,long start,long end){}
 private static ResourceLocation id(String name){return ResourceLocation.fromNamespaceAndPath("worldlogic",name);}
 private static Pose rot(float x,float y,float z){return new Pose(0,0,0,x,y,z,0,0,0);}
 private static Track track(String bone,int length,Pose middle){return new Track(bone,List.of(new Keyframe(0,ZERO,Curve.SMOOTH),new Keyframe(length*.5f,middle,Curve.SMOOTH),new Keyframe(length,ZERO,Curve.SMOOTH)));}
 private static Track loop(String bone,int length,Pose a,Pose b){return new Track(bone,List.of(new Keyframe(0,a,Curve.CATMULL_ROM),new Keyframe(length*.5f,b,Curve.CATMULL_ROM),new Keyframe(length,a,Curve.CATMULL_ROM)));}
 private static Track gait(String bone,int length,Pose p0,Pose p25,Pose p50,Pose p75){
  return new Track(bone,List.of(new Keyframe(0,p0,Curve.CATMULL_ROM),new Keyframe(length*.25f,p25,Curve.CATMULL_ROM),new Keyframe(length*.5f,p50,Curve.CATMULL_ROM),new Keyframe(length*.75f,p75,Curve.CATMULL_ROM),new Keyframe(length,p0,Curve.CATMULL_ROM)));
 }
 static{
  CLIPS.put(id("animal/forage"),new Clip(32,true,5,5,List.of(loop("head",32,rot(.30f,0,0),rot(.62f,0,0)))));
  CLIPS.put(id("animal/rest"),new Clip(48,true,8,8,List.of(loop("head",48,rot(.18f,0,0),rot(.22f,0,0)),loop("body",48,new Pose(0,0,0,0,0,0,0,.012f,0),new Pose(0,0,0,0,0,0,0,.028f,0)))));
  CLIPS.put(id("animal/alert"),new Clip(24,true,4,4,List.of(loop("head",24,rot(-.12f,-.12f,0),rot(-.12f,.12f,0)))));
  CLIPS.put(id("animal/rival"),new Clip(24,true,4,4,List.of(loop("head",24,rot(.16f,0,-.045f),rot(.28f,0,.045f)))));
  CLIPS.put(id("player/idle"),new Clip(96,true,0,0,List.of(
   gait("body",96,new Pose(0,0,0,.002f,0,0,0,.001f,0),new Pose(0,-.035f,0,-.003f,0,.002f,0,.005f,0),new Pose(0,.015f,0,.002f,0,0,0,.001f,0),new Pose(0,.025f,0,.004f,0,-.002f,0,-.003f,0)),
   gait("head",96,rot(-.002f,0,0),rot(-.004f,.007f,-.002f),rot(-.001f,0,0),rot(.003f,-.008f,.002f)),
   gait("left_arm",96,rot(.002f,0,.002f),rot(.006f,0,.004f),rot(0,0,0),rot(-.006f,0,-.004f)),
   gait("right_arm",96,rot(-.002f,0,-.002f),rot(-.006f,0,-.004f),rot(0,0,0),rot(.006f,0,.004f)),
   gait("main_hand",96,rot(.002f,0,.001f),rot(.009f,0,.003f),rot(0,0,0),rot(-.008f,0,-.003f)),
   gait("off_hand",96,rot(-.002f,0,-.001f),rot(-.009f,0,-.003f),rot(0,0,0),rot(.008f,0,.003f))
  )));
  CLIPS.put(id("player/walk"),new Clip(24,true,0,0,List.of(
   gait("body",24,new Pose(0,0,0,.018f,0,0,0,0,0),new Pose(0,-.20f,0,.012f,0,.014f,0,.003f,0),new Pose(0,.035f,0,.020f,0,0,0,0,0),new Pose(0,-.20f,0,.012f,0,-.014f,0,.003f,0)),
   gait("head",24,rot(-.004f,0,0),rot(-.010f,.002f,-.006f),rot(-.004f,0,0),rot(-.010f,-.002f,.006f)),
   gait("left_arm",24,rot(0,0,0),rot(.035f,0,.008f),rot(0,0,0),rot(-.035f,0,-.008f)),
   gait("right_arm",24,rot(0,0,0),rot(-.035f,0,-.008f),rot(0,0,0),rot(.035f,0,.008f)),
   gait("main_hand",24,rot(0,0,0),rot(.045f,0,.010f),rot(0,0,0),rot(-.045f,0,-.010f)),
   gait("off_hand",24,rot(0,0,0),rot(-.045f,0,-.010f),rot(0,0,0),rot(.045f,0,.010f))
  )));
  CLIPS.put(id("player/run"),new Clip(16,true,0,0,List.of(
   gait("body",16,new Pose(0,0,0,-.055f,0,0,0,0,0),new Pose(0,-.38f,0,-.075f,0,.024f,0,.006f,0),new Pose(0,.12f,0,-.060f,0,0,0,0,0),new Pose(0,-.38f,0,-.075f,0,-.024f,0,.006f,0)),
   gait("head",16,rot(.018f,0,0),rot(.025f,.003f,-.008f),rot(.018f,0,0),rot(.025f,-.003f,.008f)),
   gait("left_arm",16,rot(0,0,0),rot(.065f,0,.012f),rot(0,0,0),rot(-.065f,0,-.012f)),
   gait("right_arm",16,rot(0,0,0),rot(-.065f,0,-.012f),rot(0,0,0),rot(.065f,0,.012f)),
   gait("main_hand",16,rot(0,0,0),rot(.075f,0,.015f),rot(0,0,0),rot(-.075f,0,-.015f)),
   gait("off_hand",16,rot(0,0,0),rot(-.075f,0,-.015f),rot(0,0,0),rot(.075f,0,.015f))
  )));
  CLIPS.put(id("player/tool_test"),new Clip(20,false,3,4,List.of(track("right_arm",20,rot(-.8f,0,.1f)),track("left_arm",20,rot(-.35f,0,-.12f)))));
 }
 public static void registerAddon(ResourceLocation id,Clip clip){
  Objects.requireNonNull(id);Objects.requireNonNull(clip);
  if(id.getNamespace().equals("worldlogic")||id.getNamespace().equals("minecraft"))throw new IllegalArgumentException("Reserved animation namespace");
  if(CLIPS.size()>=2048&&!CLIPS.containsKey(id))throw new IllegalStateException("Clip registry limit");
  var old=CLIPS.putIfAbsent(id,clip);if(old!=null&&!old.equals(clip))throw new IllegalArgumentException("Conflicting clip "+id);
 }
 public static void registerJson(ResourceLocation id,java.io.Reader json){registerAddon(id,AnimationJson.parse(json));}
 public static Optional<Clip> clip(ResourceLocation id){return id==null?Optional.empty():Optional.ofNullable(CLIPS.get(id));}
 public static synchronized void registerRoutine(ResourceLocation species,Routine routine,ResourceLocation clip){
  Objects.requireNonNull(species);Objects.requireNonNull(routine);Objects.requireNonNull(clip);
  String ns=species.getNamespace();
  if(ns.equals("worldlogic")||ns.equals("minecraft")||!ns.equals(clip.getNamespace()))throw new IllegalArgumentException("Routine namespace");
  if(AnimationRuntime.clip(clip).filter(Clip::loop).isEmpty())throw new IllegalArgumentException("Routine requires a registered loop");
  var key=new RoutineKey(species,routine);
  if(ROUTINES.size()>=2048&&!ROUTINES.containsKey(key))throw new IllegalStateException("Routine registry limit");
  var old=ROUTINES.putIfAbsent(key,clip);
  if(old!=null&&!old.equals(clip))throw new IllegalArgumentException("Conflicting routine "+key);
 }
 public static Optional<ResourceLocation> routineClip(ResourceLocation species,Routine routine){
  if(species==null||routine==null)return Optional.empty();
  var custom=ROUTINES.get(new RoutineKey(species,routine));if(custom!=null)return Optional.of(custom);
  return Optional.ofNullable(switch(routine){case IDLE->null;case FORAGE->id("animal/forage");case REST->id("animal/rest");case GUARD->id("animal/alert");case RIVAL->id("animal/rival");});
 }
 private static boolean motionLoop(ResourceLocation species,ResourceLocation id){
  if(!species.getNamespace().equals(id.getNamespace()))return false;
  return clip(id).filter(Clip::loop).map(c->c.tracks().stream().allMatch(t->t.frames().getFirst().tick()==0&&t.frames().getLast().tick()==c.lengthTicks()&&t.frames().getFirst().pose().equals(t.frames().getLast().pose()))).orElse(false);
 }
 public static synchronized void registerLocomotion(ResourceLocation species,LocomotionProfile profile){
  Objects.requireNonNull(species);Objects.requireNonNull(profile);String ns=species.getNamespace();
  if(ns.equals("minecraft")||ns.equals("worldlogic")||!motionLoop(species,profile.walk())||profile.run().isPresent()&&!motionLoop(species,profile.run().get()))throw new IllegalArgumentException("Locomotion requires owned seamless registered loops");
  if(LOCOMOTION.size()>=2048&&!LOCOMOTION.containsKey(species))throw new IllegalStateException("Locomotion registry limit");
  var old=LOCOMOTION.putIfAbsent(species,profile);if(old!=null&&!old.equals(profile))throw new IllegalArgumentException("Conflicting locomotion profile");
 }
 public static Optional<LocomotionProfile> locomotion(ResourceLocation species){return species==null?Optional.empty():Optional.ofNullable(LOCOMOTION.get(species));}
 private static boolean server(LivingEntity e){return e.level() instanceof ServerLevel l&&l.getServer().isSameThread()&&!(e instanceof FakePlayer);}
 public static Optional<UUID> play(LivingEntity e,ResourceLocation id,int priority,int ticks){
  if(!server(e)||!e.isAddedToLevel()||!e.isAlive()||priority<1||priority>100||ticks<1||ticks>1200)return Optional.empty();
  return begin(e,id,priority,ticks);
 }
 private static Optional<UUID> begin(LivingEntity e,ResourceLocation id,int priority,int ticks){
  if(id==null)return Optional.empty();var clip=CLIPS.get(id);if(clip==null||!clip.loop()&&ticks!=clip.lengthTicks())return Optional.empty();
  long now=e.level().getGameTime();var old=ACTIVE.get(e);if(old!=null&&old.end>now&&old.priority>priority)return Optional.empty();
  var a=new Action(id,UUID.randomUUID(),priority,now,now+ticks);ACTIVE.put(e,a);AnimationSync.send(e,a,now);return Optional.of(a.token);
 }
 public static boolean stop(LivingEntity e,UUID token){
  if(!server(e)||token==null)return false;var a=ACTIVE.get(e);if(a==null||!a.token.equals(token))return false;
  ACTIVE.remove(e);AnimationSync.send(e,null,e.level().getGameTime());return true;
 }
 public static Optional<Playback> playback(LivingEntity e){
  if(e.level().isClientSide)return AnimationSync.client(e,0);
  if(!server(e))return Optional.empty();long now=e.level().getGameTime();var a=ACTIVE.get(e);
  return a==null||a.end<=now?Optional.empty():Optional.of(new Playback(a.id,a.token,a.priority,Math.max(0,now-a.start),a.end-now));
 }
 static boolean stationaryRest(PathfinderMob m){
  return m.onGround()&&!m.isInWater()&&m.hurtTime==0&&m.getTarget()==null&&m.getNavigation().isDone()&&m.getDeltaMovement().horizontalDistanceSqr()<=.0025;
 }
 private static boolean isRest(PathfinderMob m,Action a){
  return a!=null&&a.priority==0&&routineClip(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()),Routine.REST).filter(a.id::equals).isPresent();
 }
 public static void tick(EntityTickEvent.Post event){
  if(!(event.getEntity() instanceof LivingEntity e)||!server(e))return;
  long now=e.level().getGameTime();var a=ACTIVE.get(e);
  if(a!=null&&(!e.isAlive()||now>=a.end)){ACTIVE.remove(e);AnimationSync.send(e,null,now);a=null;}
  if(!(e instanceof PathfinderMob m))return;
  // Do not wait for the staggered routine survey when a resting animal is injured or moves.
  if(isRest(m,a)&&(!stationaryRest(m)||FaunaBehavior.currentMode(m)!=dev.minemods.worldlogic.api.WorldLogicFauna.Mode.REST)){stop(e,a.token);a=null;}
  if(Math.floorMod(m.tickCount+m.getId(),10)!=0)return;
  ResourceLocation desired=null;
  if(e.isAlive()&&e.level() instanceof ServerLevel l&&FaunaRuntime.active(l)&&FaunaRuntime.profile(m)!=null&&!FaunaRuntime.managed(m)&&m.onGround()&&!m.isInWater()&&m.getTarget()==null){
   Routine routine=switch(FaunaBehavior.currentMode(m)){
    case IDLE->m.getNavigation().isDone()?Routine.IDLE:null;
    case FORAGE->m.getNavigation().isDone()?Routine.FORAGE:null;
    case REST->stationaryRest(m)?Routine.REST:null;
    case RIVAL->Routine.RIVAL;
    case GUARD->Routine.GUARD;
    default->null;
   };
   if(routine!=null)desired=routineClip(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()),routine).orElse(null);
  }
  if(a!=null&&a.priority>0)return;
  if(desired==null){if(a!=null)stop(e,a.token);return;}
  if(a==null||!a.id.equals(desired)){begin(e,desired,0,100);return;}
  if(a.end-now<=30){var renewed=new Action(a.id,a.token,0,a.start,now+100);ACTIVE.put(e,renewed);AnimationSync.send(e,renewed,now);}
 }
 public static void track(PlayerEvent.StartTracking event){
  if(!(event.getEntity() instanceof ServerPlayer p)||p instanceof FakePlayer||!(event.getTarget() instanceof LivingEntity e))return;
  var a=ACTIVE.get(e);long now=e.level().getGameTime();if(a!=null&&a.end>now)AnimationSync.sendTo(p,e,a,now);
 }
}
