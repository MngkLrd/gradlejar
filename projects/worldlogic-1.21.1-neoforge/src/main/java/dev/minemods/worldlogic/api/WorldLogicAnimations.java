package dev.minemods.worldlogic.api;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import dev.minemods.worldlogic.AnimationRuntime;

/** Common animation API. No client class references; safe on a dedicated server. */
public final class WorldLogicAnimations{
 private WorldLogicAnimations(){}
 public static final int API_VERSION=1,API_REVISION=4;
 public enum Routine{IDLE,FORAGE,REST,GUARD,RIVAL}
 public enum BlendMode{ADDITIVE,OVERRIDE}
 public enum Curve{LINEAR,SMOOTH,EASE_IN,EASE_OUT,CATMULL_ROM,STEP}

 /** Additive model-space translation (pixels), rotation (radians), scale delta. */
 public record Pose(float x,float y,float z,float rx,float ry,float rz,float sx,float sy,float sz){
  public static final Pose ZERO=new Pose(0,0,0,0,0,0,0,0,0);
  public Pose{
   for(float v:new float[]{x,y,z,rx,ry,rz,sx,sy,sz})if(!Float.isFinite(v)||Math.abs(v)>64)throw new IllegalArgumentException("Invalid pose");
   if(Math.abs(sx)>1||Math.abs(sy)>1||Math.abs(sz)>1)throw new IllegalArgumentException("Scale delta");
  }
  /** Shortest-path angular interpolation prevents a wrap-around snap at +/- PI. */
  public Pose lerp(Pose b,float t){
   t=clamp(t);
   return new Pose(mix(x,b.x,t),mix(y,b.y,t),mix(z,b.z,t),
    angle(rx,b.rx,t),angle(ry,b.ry,t),angle(rz,b.rz,t),
    mix(sx,b.sx,t),mix(sy,b.sy,t),mix(sz,b.sz,t));
  }
  /** Compose a weighted additive layer. Scale deltas compose multiplicatively. */
  public Pose additive(Pose b,float t){
   t=clamp(t);
   return new Pose(limit(x+b.x*t),limit(y+b.y*t),limit(z+b.z*t),limit(rx+b.rx*t),limit(ry+b.ry*t),limit(rz+b.rz*t),
    scale(sx,b.sx,t),scale(sy,b.sy,t),scale(sz,b.sz,t));
  }
  private static float mix(float a,float b,float t){return a+(b-a)*t;}
  private static float limit(float v){return Math.max(-64,Math.min(64,v));}
  private static float scale(float a,float b,float t){return Math.max(-.95f,Math.min(1f,(1+a)*(1+b*t)-1));}
  private static float angle(float a,float b,float t){return a+wrapRadians(b-a)*t;}
  private static float wrapRadians(float v){float tau=(float)(Math.PI*2);v%=tau;if(v>Math.PI)v-=tau;if(v< -Math.PI)v+=tau;return v;}
  private static float clamp(float t){if(!Float.isFinite(t))return 0;return Math.max(0,Math.min(1,t));}
 }

 /** One ordered contribution to a bone. OVERRIDE replaces lower-priority secondary layers, not vanilla pose. */
 public record PoseLayer(Pose pose,float weight,int priority,BlendMode mode){
  public PoseLayer{Objects.requireNonNull(pose);Objects.requireNonNull(mode);if(!Float.isFinite(weight)||weight<0||weight>1||priority< -1000||priority>1000)throw new IllegalArgumentException("Pose layer");}
 }
 /** Stable, deterministic layer composition shared by first-person, third-person and addon renderers. */
 public static Pose mix(Pose base,List<PoseLayer> layers){
  Objects.requireNonNull(base);Objects.requireNonNull(layers);
  if(layers.isEmpty())return base;
  var ordered=new ArrayList<>(layers);ordered.sort(Comparator.comparingInt(PoseLayer::priority));
  Pose result=base;
  for(var layer:ordered)result=layer.mode()==BlendMode.ADDITIVE?result.additive(layer.pose(),layer.weight()):result.lerp(layer.pose(),layer.weight());
  return result;
 }

 public record LocomotionProfile(ResourceLocation walk,Optional<ResourceLocation> run,float runStart,float runFull){
  public LocomotionProfile{Objects.requireNonNull(walk);Objects.requireNonNull(run);if(!Float.isFinite(runStart)||!Float.isFinite(runFull)||runStart<.10f||runFull>1||runFull<=runStart)throw new IllegalArgumentException("Locomotion speed bounds");}
 }
 public record LocomotionWeights(float walk,float run){public float total(){return walk+run;}}
 public static LocomotionWeights locomotionWeights(LocomotionProfile profile,float speed){
  if(!Float.isFinite(speed))return new LocomotionWeights(0,0);
  float moving=smooth((speed-.04f)/.26f),run=profile.run().isPresent()?smooth((speed-profile.runStart())/(profile.runFull()-profile.runStart())):0;
  return new LocomotionWeights(moving*(1-run),moving*run);
 }
 private static float smooth(float t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
 public static float locomotionPhase(float limbPosition){if(!Float.isFinite(limbPosition))return 0;double cycle=limbPosition*.6662/(Math.PI*2);return (float)(cycle-Math.floor(cycle));}

 public record Keyframe(float tick,Pose pose,Curve curve){
  public Keyframe{Objects.requireNonNull(pose);Objects.requireNonNull(curve);if(!Float.isFinite(tick)||tick<0)throw new IllegalArgumentException("Keyframe time");}
 }
 /** A track is also its own bone mask and blend policy. The two-argument constructor preserves rev0 addon source compatibility. */
 public record Track(String bone,List<Keyframe> frames,BlendMode blendMode,float weight,int priority){
  public Track(String bone,List<Keyframe> frames){this(bone,frames,BlendMode.ADDITIVE,1,0);}
  public Track{
   Objects.requireNonNull(bone);Objects.requireNonNull(blendMode);frames=List.copyOf(frames);
   if(!bone.matches("[a-z0-9_./-]{1,64}")||frames.isEmpty()||frames.size()>128||!Float.isFinite(weight)||weight<0||weight>1||priority< -100||priority>100)throw new IllegalArgumentException("Track");
   float last=-1;for(var k:frames){if(k.tick()<=last)throw new IllegalArgumentException("Keyframe order");last=k.tick();}
  }
  public Pose sample(float tick){return sample(tick,false);}
  /** Time-aware cubic interpolation; looped clips wrap their tangent neighbours across the seam. */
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
   t=switch(a.curve()){case LINEAR->t;case SMOOTH->t*t*(3-2*t);case EASE_IN->t*t;case EASE_OUT->1-(1-t)*(1-t);case STEP->0;case CATMULL_ROM->t;};
   return a.pose().lerp(b.pose(),t);
  }
  private static Pose cubic(Keyframe before,Keyframe a,Keyframe b,Keyframe after,float t,float beforeTick,float afterTick,boolean hasBefore,boolean hasAfter){
   float t0=beforeTick,t1=a.tick(),t2=b.tick(),t3=afterTick;
   Pose p0=before==null?a.pose():before.pose(),p3=after==null?b.pose():after.pose();
   return new Pose(
    hermite(p0.x(),a.pose().x(),b.pose().x(),p3.x(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.y(),a.pose().y(),b.pose().y(),p3.y(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.z(),a.pose().z(),b.pose().z(),p3.z(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermiteAngle(p0.rx(),a.pose().rx(),b.pose().rx(),p3.rx(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermiteAngle(p0.ry(),a.pose().ry(),b.pose().ry(),p3.ry(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermiteAngle(p0.rz(),a.pose().rz(),b.pose().rz(),p3.rz(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.sx(),a.pose().sx(),b.pose().sx(),p3.sx(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.sy(),a.pose().sy(),b.pose().sy(),p3.sy(),t,t0,t1,t2,t3,hasBefore,hasAfter),
    hermite(p0.sz(),a.pose().sz(),b.pose().sz(),p3.sz(),t,t0,t1,t2,t3,hasBefore,hasAfter));
  }
  private static float hermiteAngle(float p0,float p1,float p2,float p3,float t,float t0,float t1,float t2,float t3,boolean hasBefore,boolean hasAfter){
   float u0=p1+wrap(p0-p1),u2=p1+wrap(p2-p1),u3=u2+wrap(p3-p2);
   return hermite(u0,p1,u2,u3,t,t0,t1,t2,t3,hasBefore,hasAfter);
  }
  private static float wrap(float v){float tau=(float)(Math.PI*2);v%=tau;if(v>Math.PI)v-=tau;if(v< -Math.PI)v+=tau;return v;}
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

 /** Current server playback on one namespaced channel. */
 public record Playback(ResourceLocation clip,UUID token,int priority,long elapsedTicks,long remainingTicks,ResourceLocation channel){
  public Playback(ResourceLocation clip,UUID token,int priority,long elapsedTicks,long remainingTicks){this(clip,token,priority,elapsedTicks,remainingTicks,ResourceLocation.fromNamespaceAndPath("worldlogic","action"));}
  public Playback{Objects.requireNonNull(clip);Objects.requireNonNull(token);Objects.requireNonNull(channel);}
 }

 public interface Contract{
  void registerClip(ResourceLocation id,Clip clip);
  void registerJson(ResourceLocation id,java.io.Reader json);
  Optional<Clip> clip(ResourceLocation id);
  void registerRoutine(ResourceLocation species,Routine routine,ResourceLocation clip);
  Optional<ResourceLocation> routineClip(ResourceLocation species,Routine routine);
  void registerLocomotion(ResourceLocation species,LocomotionProfile profile);
  Optional<LocomotionProfile> locomotion(ResourceLocation species);
  /** Legacy single action channel. Higher priority wins. */
  Optional<UUID> play(LivingEntity entity,ResourceLocation clip,int priority,int durationTicks);
  /** Independent addon channel. Up to eight channels may be active on one entity. */
  Optional<UUID> playLayer(LivingEntity entity,ResourceLocation channel,ResourceLocation clip,int priority,int durationTicks);
  boolean stop(LivingEntity entity,UUID token);
  /** Highest-priority action, retained for rev0 consumers. */
  Optional<Playback> playback(LivingEntity entity);
  /** All active channels in deterministic priority order. */
  List<Playback> playbacks(LivingEntity entity);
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
  public Optional<UUID> playLayer(LivingEntity entity,ResourceLocation channel,ResourceLocation clip,int priority,int durationTicks){return AnimationRuntime.playLayer(entity,channel,clip,priority,durationTicks);}
  public boolean stop(LivingEntity entity,UUID token){return AnimationRuntime.stop(entity,token);}
  public Optional<Playback> playback(LivingEntity entity){return AnimationRuntime.playback(entity);}
  public List<Playback> playbacks(LivingEntity entity){return AnimationRuntime.playbacks(entity);}
 });}
}
