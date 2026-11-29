package dev.minemods.worldlogic.api;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import dev.minemods.worldlogic.AnimationRuntime;

/** Common API. No client class references; safe on a dedicated server. */
public final class WorldLogicAnimations{
 private WorldLogicAnimations(){}
 public static final int API_VERSION=1,API_REVISION=3;
 /** Core-selected visual routines; never gameplay commands. */
 public enum Routine{IDLE,FORAGE,REST,GUARD,RIVAL}
 /** Additive locomotion loops; actual vanilla walk phase drives playback, not a second movement controller. */
 public record LocomotionProfile(ResourceLocation walk,Optional<ResourceLocation> run,float runStart,float runFull){public LocomotionProfile{Objects.requireNonNull(walk);Objects.requireNonNull(run);if(!Float.isFinite(runStart)||!Float.isFinite(runFull)||runStart<.10f||runFull>1||runFull<=runStart)throw new IllegalArgumentException("Locomotion speed bounds");}}
 public record LocomotionWeights(float walk,float run){public float total(){return walk+run;}}
 public static LocomotionWeights locomotionWeights(LocomotionProfile profile,float speed){
  if(!Float.isFinite(speed))return new LocomotionWeights(0,0);
  float moving=smooth((speed-.04f)/.26f),run=profile.run().isPresent()?smooth((speed-profile.runStart())/(profile.runFull()-profile.runStart())):0;
  return new LocomotionWeights(moving*(1-run),moving*run);
 }
 private static float smooth(float t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
 public static float locomotionPhase(float limbPosition){if(!Float.isFinite(limbPosition))return 0;double cycle=limbPosition*.6662/(Math.PI*2);return (float)(cycle-Math.floor(cycle));}
 public enum Curve{LINEAR,SMOOTH,CATMULL_ROM,STEP}
 /** Additive model-space translation (pixels), rotation (radians), scale delta. */
 public record Pose(float x,float y,float z,float rx,float ry,float rz,float sx,float sy,float sz){
  public static final Pose ZERO=new Pose(0,0,0,0,0,0,0,0,0);
  public Pose{for(float v:new float[]{x,y,z,rx,ry,rz,sx,sy,sz})if(!Float.isFinite(v)||Math.abs(v)>64)throw new IllegalArgumentException("Invalid pose");
   if(Math.abs(sx)>1||Math.abs(sy)>1||Math.abs(sz)>1)throw new IllegalArgumentException("Scale delta");
  }
  public Pose lerp(Pose b,float t){return new Pose(mix(x,b.x,t),mix(y,b.y,t),mix(z,b.z,t),mix(rx,b.rx,t),mix(ry,b.ry,t),mix(rz,b.rz,t),mix(sx,b.sx,t),mix(sy,b.sy,t),mix(sz,b.sz,t));}
  private static float mix(float a,float b,float t){return a+(b-a)*t;}
 }
 public record Keyframe(float tick,Pose pose,Curve curve){
  public Keyframe{Objects.requireNonNull(pose);Objects.requireNonNull(curve);if(!Float.isFinite(tick)||tick<0)throw new IllegalArgumentException("Keyframe time");}
 }
 public record Track(String bone,List<Keyframe> frames){
  public Track{Objects.requireNonNull(bone);frames=List.copyOf(frames);if(!bone.matches("[a-z0-9_./-]{1,64}")||frames.isEmpty()||frames.size()>128)throw new IllegalArgumentException("Track");float last=-1;for(var k:frames){if(k.tick()<=last)throw new IllegalArgumentException("Keyframe order");last=k.tick();}}
  public Pose sample(float tick){return sample(tick,false);}
  /** Samples a loop-aware cubic segment when the clip repeats. */
  public Pose sample(float tick,boolean loop){
   var first=frames.getFirst();var last=frames.getLast();
   if(!Float.isFinite(tick))tick=first.tick();
   if(tick<=first.tick())return first.pose();
   if(tick>=last.tick())return last.pose();
   int lo=0,hi=frames.size()-1;
   while(hi-lo>1){int mid=(lo+hi)/2;if(frames.get(mid).tick()<=tick)lo=mid;else hi=mid;}
   var a=frames.get(lo);var b=frames.get(hi);float t=(tick-a.tick())/(b.tick()-a.tick());
   if(a.curve()==Curve.CATMULL_ROM){
    boolean periodic=loop&&frames.size()>2&&first.tick()==0&&first.pose().equals(last.pose());
    Keyframe before=null,after=null;float beforeTick=a.tick(),afterTick=b.tick();
    if(lo>0){before=frames.get(lo-1);beforeTick=before.tick();}
    else if(periodic){before=frames.get(frames.size()-2);beforeTick=before.tick()-last.tick();}
    if(hi<frames.size()-1){after=frames.get(hi+1);afterTick=after.tick();}
    else if(periodic){after=frames.get(1);afterTick=after.tick()+last.tick();}
    return cubic(before,a,b,after,t,beforeTick,afterTick,before!=null,after!=null);
   }
   t=switch(a.curve()){case LINEAR->t;case SMOOTH->t*t*(3-2*t);case STEP->0;case CATMULL_ROM->t;};
   return a.pose().lerp(b.pose(),t);
  }
  private static Pose cubic(Keyframe before,Keyframe a,Keyframe b,Keyframe after,float t,float beforeTick,float afterTick,boolean hasBefore,boolean hasAfter){
   float t0=beforeTick,t1=a.tick(),t2=b.tick(),t3=afterTick,dt=t2-t1;
   Pose p0=before==null?a.pose():before.pose(),p3=after==null?b.pose():after.pose();
   return new Pose(
    hermite(p0.x(),a.pose().x(),b.pose().x(),p3.x(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.y(),a.pose().y(),b.pose().y(),p3.y(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.z(),a.pose().z(),b.pose().z(),p3.z(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.rx(),a.pose().rx(),b.pose().rx(),p3.rx(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.ry(),a.pose().ry(),b.pose().ry(),p3.ry(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.rz(),a.pose().rz(),b.pose().rz(),p3.rz(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.sx(),a.pose().sx(),b.pose().sx(),p3.sx(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.sy(),a.pose().sy(),b.pose().sy(),p3.sy(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.sz(),a.pose().sz(),b.pose().sz(),p3.sz(),t,t0,t1,t2,t3,hasBefore,hasAfter));
  }
  private static float hermite(float p0,float p1,float p2,float p3,float t,float t0,float t1,float t2,float t3,boolean hasBefore,boolean hasAfter){
   float dt=t2-t1,m1=hasBefore?(p2-p0)/(t2-t0):0,m2=hasAfter?(p3-p1)/(t3-t1):0;
   float tSq=t*t,tCu=tSq*t;
   return (2*tCu-3*tSq+1)*p1+(tCu-2*tSq+t)*dt*m1+(-2*tCu+3*tSq)*p2+(tCu-tSq)*dt*m2;
  }
 }
 public record Clip(int lengthTicks,boolean loop,int fadeInTicks,int fadeOutTicks,List<Track> tracks){
  public Clip{tracks=List.copyOf(tracks);if(lengthTicks<1||lengthTicks>1200||fadeInTicks<0||fadeOutTicks<0||fadeInTicks+fadeOutTicks>lengthTicks||tracks.isEmpty()||tracks.size()>64)throw new IllegalArgumentException("Clip");
   Set<String> seen=new HashSet<>();for(var t:tracks)if(!seen.add(t.bone())||t.frames().getLast().tick()>lengthTicks)throw new IllegalArgumentException("Duplicate bone or out of range keyframe");}
  public float time(float elapsed){return loop?Math.max(0,elapsed)%lengthTicks:Math.max(0,Math.min(lengthTicks,elapsed));}
  public float weight(float elapsed,float remaining){return Math.min(fadeInTicks==0?1:smooth(elapsed/fadeInTicks),fadeOutTicks==0?1:smooth(remaining/fadeOutTicks));}
  private static float smooth(float t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
 }
 public record Playback(ResourceLocation clip,UUID token,int priority,long elapsedTicks,long remainingTicks){}
 public interface Contract{
  /** Register immutable clips during common setup on BOTH sides. */
  void registerClip(ResourceLocation id,Clip clip);
  void registerJson(ResourceLocation id,java.io.Reader json);
  Optional<Clip> clip(ResourceLocation id);
  /** Common setup on both sides; a registered loop in the species namespace. */
  void registerRoutine(ResourceLocation species,Routine routine,ResourceLocation clip);
  /** Effective registered or built-in fallback, empty if no idle override. */
  Optional<ResourceLocation> routineClip(ResourceLocation species,Routine routine);
  void registerLocomotion(ResourceLocation species,LocomotionProfile profile);
  Optional<LocomotionProfile> locomotion(ResourceLocation species);
  /** Accepted actions only; server thread. Higher priority wins. Duration in game ticks. */
  Optional<UUID> play(LivingEntity entity,ResourceLocation clip,int priority,int durationTicks);
  boolean stop(LivingEntity entity,UUID token);
  Optional<Playback> playback(LivingEntity entity);
 }
 public static final WorldLogicCapabilities.Key<Contract> KEY=new WorldLogicCapabilities.Key<>(ResourceLocation.fromNamespaceAndPath("worldlogic","animations"),1,Contract.class);
 public static void register(){WorldLogicCapabilities.register(KEY,API_REVISION,"worldlogic",new Contract(){
  public void registerClip(ResourceLocation id,Clip clip){AnimationRuntime.registerAddon(id,clip);}
  public void registerJson(ResourceLocation id,java.io.Reader json){AnimationRuntime.registerJson(id,json);}
  public Optional<Clip> clip(ResourceLocation id){return AnimationRuntime.clip(id);}
  public void registerRoutine(ResourceLocation species,Routine routine,ResourceLocation clip){AnimationRuntime.registerRoutine(species,routine,clip);}
  public Optional<ResourceLocation> routineClip(ResourceLocation species,Routine routine){return AnimationRuntime.routineClip(species,routine);}
  public void registerLocomotion(ResourceLocation species,LocomotionProfile profile){AnimationRuntime.registerLocomotion(species,profile);}
  public Optional<LocomotionProfile> locomotion(ResourceLocation species){return AnimationRuntime.locomotion(species);}
  public Optional<UUID> play(LivingEntity entity,ResourceLocation clip,int priority,int durationTicks){return AnimationRuntime.play(entity,clip,priority,durationTicks);}
  public boolean stop(LivingEntity entity,UUID token){return AnimationRuntime.stop(entity,token);}
  public Optional<Playback> playback(LivingEntity entity){return AnimationRuntime.playback(entity);}
 });}
}
