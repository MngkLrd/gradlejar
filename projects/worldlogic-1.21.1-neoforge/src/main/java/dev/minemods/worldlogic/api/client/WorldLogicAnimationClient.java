package dev.minemods.worldlogic.api.client;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.Wolf;
import net.neoforged.fml.ModList;
import dev.minemods.worldlogic.AnimationRuntime;
import dev.minemods.worldlogic.TreeDescentSync;
import dev.minemods.worldlogic.api.WorldLogicAnimations.*;
import dev.minemods.worldlogic.api.WorldLogicAnimations.Pose;
import dev.minemods.worldlogic.mixin.client.QuadrupedAnimationAccess;
import dev.minemods.worldlogic.mixin.client.WolfAnimationAccess;

/** CLIENT ONLY. Register semantic bone bindings, not a second animation engine.
 * Apply after vanilla pose setup and close the returned scope after rendering. */
public final class WorldLogicAnimationClient{
 private WorldLogicAnimationClient(){}
 private static final Map<EntityType<?>,Function<EntityModel<?>,Map<String,ModelPart>>> RIGS=new ConcurrentHashMap<>();
 private static final Set<EntityType<?>> REPORTED=Collections.newSetFromMap(new IdentityHashMap<>());
 private static final boolean EXTERNAL_CEM=ModList.get().isLoaded("entity_model_features")||ModList.get().isLoaded("optifine");
 private static final Scope EMPTY=new Scope();
 private static final Map<LivingEntity,Transition> TRANSITIONS=new WeakHashMap<>();
 private static final class Transition{Playback current,previous;long lastTick,changed,previousAt;float previousWeight;}
 public static void registerRig(EntityType<?> type,Function<EntityModel<?>,Map<String,ModelPart>> binder){
  Objects.requireNonNull(type);Objects.requireNonNull(binder);if(RIGS.putIfAbsent(type,binder)!=null)throw new IllegalArgumentException("Duplicate rig "+type);
 }
 private record Saved(float x,float y,float z,float rx,float ry,float rz,float sx,float sy,float sz){
  static Saved capture(ModelPart b){return new Saved(b.x,b.y,b.z,b.xRot,b.yRot,b.zRot,b.xScale,b.yScale,b.zScale);}
  void restore(ModelPart b){b.x=x;b.y=y;b.z=z;b.xRot=rx;b.yRot=ry;b.zRot=rz;b.xScale=sx;b.yScale=sy;b.zScale=sz;}
 }
 public static final class Scope implements AutoCloseable{
  private final IdentityHashMap<ModelPart,Saved> saved=new IdentityHashMap<>();
  private void apply(ModelPart b,Pose p,float weight){
   if(b==null||weight<=0)return;saved.computeIfAbsent(b,Saved::capture);
   b.x+=p.x()*weight;b.y+=p.y()*weight;b.z+=p.z()*weight;
   b.xRot+=p.rx()*weight;b.yRot+=p.ry()*weight;b.zRot+=p.rz()*weight;
   b.xScale*=Math.max(.05f,1+p.sx()*weight);b.yScale*=Math.max(.05f,1+p.sy()*weight);b.zScale*=Math.max(.05f,1+p.sz()*weight);
  }
  @Override public void close(){saved.forEach((b,s)->s.restore(b));saved.clear();}
 }
 /** Explicit bridge for item/hand/block or special renderers. No global entity state required. */
 public static Scope applyClip(Map<String,ModelPart> rig,Clip clip,float elapsed,float remaining,float layerWeight){
  var scope=new Scope();if(!Float.isFinite(elapsed)||!Float.isFinite(remaining)||!Float.isFinite(layerWeight))return scope;
  apply(scope,rig,clip,elapsed,remaining,Math.max(0,Math.min(1,layerWeight)));return scope;
 }
 private static void apply(Scope scope,Map<String,ModelPart> rig,Clip clip,float elapsed,float remaining,float weight){
  float t=clip.time(elapsed),w=clip.weight(elapsed,remaining)*weight;
  for(var track:clip.tracks())scope.apply(rig.get(track.bone()),track.sample(t),w);
 }
 private static Map<String,ModelPart> nativeRig(EntityModel<?> model){
  if(model instanceof PlayerModel<?> m)return Map.of("head",m.head,"body",m.body,"left_arm",m.leftArm,"right_arm",m.rightArm,"left_leg",m.leftLeg,"right_leg",m.rightLeg);
  if(EXTERNAL_CEM)return Map.of();
  if(model instanceof QuadrupedAnimationAccess m)return Map.of("head",m.worldlogic$head(),"body",m.worldlogic$body(),"right_hind_leg",m.worldlogic$rightHind(),"left_hind_leg",m.worldlogic$leftHind(),"right_front_leg",m.worldlogic$rightFront(),"left_front_leg",m.worldlogic$leftFront());
  if(model instanceof WolfAnimationAccess m)return Map.of("head",m.worldlogic$head(),"body",m.worldlogic$body(),"tail",m.worldlogic$tail(),"right_hind_leg",m.worldlogic$rightHind(),"left_hind_leg",m.worldlogic$leftHind(),"right_front_leg",m.worldlogic$rightFront(),"left_front_leg",m.worldlogic$leftFront());
  return Map.of();
 }
 /** Sample the same active clip for custom item/hand renderers without a model binding. */
 public static Optional<Pose> sample(LivingEntity e,String bone,float partial){
  if(!Float.isFinite(partial))return Optional.empty();partial=Math.max(0,Math.min(1,partial));
  var playback=AnimationRuntime.playback(e);if(playback.isEmpty())return Optional.empty();var a=playback.get();var clip=AnimationRuntime.clip(a.clip()).orElse(null);if(clip==null)return Optional.empty();
  float elapsed=a.elapsedTicks()+partial,remaining=a.remainingTicks()-partial;
  for(var track:clip.tracks())if(track.bone().equals(bone))return Optional.of(Pose.ZERO.lerp(track.sample(clip.time(elapsed)),clip.weight(elapsed,remaining)));
  return Optional.empty();
 }
 /** Opt-in root support for a recumbent rig in standard 24px-foot-plane model space.
  * One transformed-box maximum per cuboid, only while a ground_root track contributes.
  * This is render-only; never moves the entity, alters its hitbox or samples the world. */
 private static void ground(Scope scope,Map<String,ModelPart> rig,LivingEntity entity){
  var root=rig.get("ground_root");
  if(root==null||!scope.saved.containsKey(root)||!entity.onGround()||entity.isInWater())return;
  float[] bottom={Float.NEGATIVE_INFINITY};
  root.visit(new com.mojang.blaze3d.vertex.PoseStack(),(pose,path,index,cube)->{
   var m=pose.pose();
   // ModelPart.visit matrices use blocks; cube bounds are model pixels.
   float x=m.m01()>=0?cube.maxX:cube.minX;
   float y=m.m11()>=0?cube.maxY:cube.minY;
   float z=m.m21()>=0?cube.maxZ:cube.minZ;
   float value=m.m01()*x+m.m11()*y+m.m21()*z+16f*m.m31();
   if(Float.isFinite(value))bottom[0]=Math.max(bottom[0],value);
  });
  if(Float.isFinite(bottom[0]))scope.apply(root,new Pose(0,Math.max(-16f,Math.min(16f,24f-bottom[0])),0,0,0,0,0,0,0),1);
 }
 private static boolean groundedClip(Clip clip){return clip.tracks().stream().anyMatch(t->t.bone().equals("ground_root"));}
 private static float smooth(float t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
 private static void blend(Scope scope,Map<String,ModelPart> rig,LivingEntity e,Optional<Playback> playback,float partial){
  long now=e.level().getGameTime();var next=playback.orElse(null);var state=TRANSITIONS.computeIfAbsent(e,k->new Transition());
  boolean change=!Objects.equals(state.current==null?null:state.current.token(),next==null?null:next.token());
  if(change){
   state.previous=state.current;state.previousAt=state.lastTick;state.changed=now;state.previousWeight=state.current==null?0:1;
  }
  state.current=next;state.lastTick=now;
  float incomingDuration=5;boolean incomingSmooth=false;
  if(state.previous!=null){
   var old=state.previous;var previousClip=AnimationRuntime.clip(old.clip()).orElse(null);
   boolean grounded=previousClip!=null&&groundedClip(previousClip);
   float duration=grounded&&e.onGround()&&!e.isInWater()&&e.hurtTime==0&&e.getDeltaMovement().horizontalDistanceSqr()<=.0025?Math.max(5,Math.min(12,previousClip.fadeOutTicks())):5;
   incomingDuration=duration;incomingSmooth=grounded;
   float since=Math.max(0,now-state.changed+partial),factor=1-(grounded?smooth(since/duration):Math.min(1,since/duration));
   if(previousClip==null||factor<=0||old.remainingTicks()<=Math.max(0,now-state.previousAt)||grounded&&(!e.onGround()||e.isInWater()))state.previous=null;
   else apply(scope,rig,previousClip,old.elapsedTicks()+Math.max(0,now-state.previousAt)+partial,old.remainingTicks()-Math.max(0,now-state.previousAt)-partial,factor*state.previousWeight);
  }
  if(next!=null){
   float progress=Math.max(0,now-state.changed+partial)/incomingDuration;
   float factor=state.previous==null?1:incomingSmooth?smooth(progress):Math.min(1,progress);
   AnimationRuntime.clip(next.clip()).ifPresent(clip->{if(!groundedClip(clip)||e.onGround()&&!e.isInWater())apply(scope,rig,clip,next.elapsedTicks()+partial,next.remainingTicks()-partial,factor);});
  }else if(state.previous==null)TRANSITIONS.remove(e);
 }
 private static Pose rot(float x,float y,float z){return new Pose(0,0,0,x,y,z,0,0,0);}
 /** Called once after vanilla setupAnim. No persistent modification of renderer model parts. */
 public static Scope render(LivingEntity e,EntityModel<?> model,float partial){
  if(!e.isAlive()||e instanceof Player p&&TreeDescentSync.clientGripping(p))return EMPTY;
  var binder=RIGS.get(e.getType());Map<String,ModelPart> rig;
  try{rig=binder==null?(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("minecraft")?nativeRig(model):Map.of()):Objects.requireNonNull(binder.apply(model));}
  catch(RuntimeException ex){if(REPORTED.add(e.getType()))org.slf4j.LoggerFactory.getLogger("WorldLogic").warn("Animation rig binding failed for {}",e.getType(),ex);return EMPTY;}
  if(rig.isEmpty())return EMPTY;
  var scope=new Scope();
  float age=e.tickCount+partial;float seed=(e.getUUID().getLeastSignificantBits()&1023)*.031f;
  float move=Math.max(0,Math.min(1,e.walkAnimation.speed(partial)));
  var playback=AnimationRuntime.playback(e);
  // Preserve vanilla primary gait. Secondary breathing and head/tail inertia are additive,
  // individually phased and reduced in water, air, injury and explicit actions.
  if(!(e instanceof Player)&&e.hurtTime==0&&!e.isInWater()&&e.onGround()&&!(e instanceof Wolf w&&w.isInSittingPose())){
   float calm=1-move;float strength=playback.isPresent()?.25f:1;
   float breath=(float)Math.sin(age*.12f+seed)*.012f*calm;
   scope.apply(rig.get("body"),new Pose(0,0,0,0,0,0,0,breath,0),strength);
   scope.apply(rig.get("head"),rot((float)Math.sin(age*.19f+seed)*.018f*calm,0,(float)Math.sin(age*.12f+seed)*.012f),strength);
   scope.apply(rig.get("tail"),rot(0,(float)Math.sin(age*.24f+seed)*(.035f+.06f*move),0),strength);
  }
  blend(scope,rig,e,playback,partial);
  ground(scope,rig,e);
  // Clothes follow the transformed limb, then all original poses are restored.
  if(!scope.saved.isEmpty()&&model instanceof PlayerModel<?> m){copy(scope,m.leftSleeve,m.leftArm);copy(scope,m.rightSleeve,m.rightArm);copy(scope,m.leftPants,m.leftLeg);copy(scope,m.rightPants,m.rightLeg);copy(scope,m.jacket,m.body);copy(scope,m.hat,m.head);}
  return scope;
 }
 private static void copy(Scope scope,ModelPart target,ModelPart source){scope.saved.computeIfAbsent(target,Saved::capture);target.copyFrom(source);}
}
