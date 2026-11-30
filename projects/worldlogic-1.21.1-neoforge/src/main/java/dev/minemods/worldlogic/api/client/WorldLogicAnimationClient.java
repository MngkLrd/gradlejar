package dev.minemods.worldlogic.api.client;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import dev.minemods.worldlogic.api.WorldLogicAnimations;
import net.minecraft.world.entity.animal.Wolf;
import net.neoforged.fml.ModList;
import dev.minemods.worldlogic.AnimationRuntime;
import dev.minemods.worldlogic.PlayerAnimationMath;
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
 private static final Map<LivingEntity,Map<ResourceLocation,Transition>> TRANSITIONS=new WeakHashMap<>();
 private static final ResourceLocation PLAYER_IDLE=ResourceLocation.fromNamespaceAndPath("worldlogic","player/idle");
 private static final ResourceLocation PLAYER_WALK=ResourceLocation.fromNamespaceAndPath("worldlogic","player/walk");
 private static final ResourceLocation PLAYER_RUN=ResourceLocation.fromNamespaceAndPath("worldlogic","player/run");
 private static final int PLAYER_IDLE_TICKS=96;
 private static final LocomotionProfile PLAYER_PROFILE=new LocomotionProfile(PLAYER_WALK,Optional.of(PLAYER_RUN),.45f,.84f);
 private static final Map<Player,PlayerMotion> PLAYER_MOTION=new WeakHashMap<>();
 private static final class PlayerMotion{
  long tick=-1,airborneAt=-1,jumpAt=-1,landedAt=-1,useStoppedAt=-1;
  Vec3 position,velocity=Vec3.ZERO;
  float yaw,pitch,roll,twist,previousPitch,previousRoll,previousTwist,lastVertical,previousVertical,landingStrength;
  float useElapsedAtStop,swimWeight,previousSwimWeight,climbWeight,previousClimbWeight,mapWeight,previousMapWeight;
  ItemStack mainStack=ItemStack.EMPTY,offStack=ItemStack.EMPTY,lastUseStack=ItemStack.EMPTY;
  UseAnim lastUseAnim=UseAnim.NONE;
  InteractionHand lastUseHand=InteractionHand.MAIN_HAND;
  long mainSwapAt=-1,offSwapAt=-1;
  boolean wasOnGround,handsInitialized,wasUsing;
 }
 private record Inertia(float pitch,float roll,float twist){}
 private record UseState(UseAnim animation,InteractionHand hand,ItemStack stack,float elapsed,float weight){}
 private static final class Transition{Playback current,previous;long lastTick,changed,previousAt;float previousWeight,currentWeight;}
 private record ActionBlend(Playback current,Playback previous,float incomingWeight,float previousWeight,float previousElapsed,float previousRemaining){}
 public static void registerRig(EntityType<?> type,Function<EntityModel<?>,Map<String,ModelPart>> binder){
  Objects.requireNonNull(type);Objects.requireNonNull(binder);if(RIGS.putIfAbsent(type,binder)!=null)throw new IllegalArgumentException("Duplicate rig "+type);
 }
 private record Saved(float x,float y,float z,float rx,float ry,float rz,float sx,float sy,float sz){
  static Saved capture(ModelPart b){return new Saved(b.x,b.y,b.z,b.xRot,b.yRot,b.zRot,b.xScale,b.yScale,b.zScale);}
  void restore(ModelPart b){b.x=x;b.y=y;b.z=z;b.xRot=rx;b.yRot=ry;b.zRot=rz;b.xScale=sx;b.yScale=sy;b.zScale=sz;}
 }
 public static final class Scope implements AutoCloseable{
   private final IdentityHashMap<ModelPart,Saved> saved=new IdentityHashMap<>();
   private final IdentityHashMap<ModelPart,List<PoseLayer>> layers=new IdentityHashMap<>();
   private void apply(ModelPart b,Pose p,float weight){apply(b,p,weight,0,BlendMode.ADDITIVE);}
   private void apply(ModelPart b,Pose p,float weight,int priority,BlendMode mode){
    if(b==null||weight<=0)return;
    layers.computeIfAbsent(b,k->new ArrayList<>()).add(new PoseLayer(p,Math.max(0,Math.min(1,weight)),priority,mode));
   }
   private void flush(){
    if(layers.isEmpty())return;
    layers.forEach((b,contributions)->{
     saved.computeIfAbsent(b,Saved::capture);
     Pose p=WorldLogicAnimations.mix(Pose.ZERO,contributions);
     b.x+=p.x();b.y+=p.y();b.z+=p.z();b.xRot+=p.rx();b.yRot+=p.ry();b.zRot+=p.rz();
     b.xScale*=Math.max(.05f,1+p.sx());b.yScale*=Math.max(.05f,1+p.sy());b.zScale*=Math.max(.05f,1+p.sz());
    });
    layers.clear();
   }
   @Override public void close(){saved.forEach((b,s)->s.restore(b));saved.clear();layers.clear();}
  }
  /** Explicit bridge for item/hand/block or special renderers. No global entity state required. */
 public static Scope applyClip(Map<String,ModelPart> rig,Clip clip,float elapsed,float remaining,float layerWeight){
   var scope=new Scope();if(!Float.isFinite(elapsed)||!Float.isFinite(remaining)||!Float.isFinite(layerWeight))return scope;
   apply(scope,rig,clip,elapsed,remaining,Math.max(0,Math.min(1,layerWeight)),0);scope.flush();return scope;
  }
  private static void apply(Scope scope,Map<String,ModelPart> rig,Clip clip,float elapsed,float remaining,float weight,int layerPriority){
   float t=clip.time(elapsed),w=clip.weight(elapsed,remaining)*weight;
   for(var track:clip.tracks())scope.apply(rig.get(track.bone()),track.sample(t,clip.loop()),w*track.weight(),layerPriority+track.priority(),track.blendMode());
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
   if(!Float.isFinite(partial))return Optional.empty();partial=clamp(partial,0,1);
   var actions=transitions(e,AnimationRuntime.playbacks(e),partial);
   if(e instanceof Player player)return samplePlayerMotion(player,bone,partial,actions);
   Pose pose=sampleActions(actions,bone,partial);
   return pose.equals(Pose.ZERO)?Optional.empty():Optional.of(pose);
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
   float x=m.m01()>=0?cube.maxX:cube.minX;
   float y=m.m11()>=0?cube.maxY:cube.minY;
   float z=m.m21()>=0?cube.maxZ:cube.minZ;
   float value=m.m01()*x+m.m11()*y+m.m21()*z+16f*m.m31();
   if(Float.isFinite(value))bottom[0]=Math.max(bottom[0],value);
  });
  if(Float.isFinite(bottom[0])){scope.apply(root,new Pose(0,Math.max(-16f,Math.min(16f,24f-bottom[0])),0,0,0,0,0,0,0),1,100,BlendMode.ADDITIVE);scope.flush();}
 }
 private static boolean groundedClip(Clip clip){return clip.tracks().stream().anyMatch(t->t.bone().equals("ground_root"));}
 private static Pose rot(float x,float y,float z){return new Pose(0,0,0,x,y,z,0,0,0);}
 private static float smooth(float t){t=clamp(t,0,1);return t*t*(3-2*t);}
 private static float clamp(float v,float min,float max){return Math.max(min,Math.min(max,v));}
 private static float mix(float a,float b,float t){return a+(b-a)*t;}
 private static float wrapDegrees(float value){value%=360;if(value>=180)value-=360;if(value< -180)value+=360;return value;}
 private static List<ActionBlend> transitions(LivingEntity e,List<Playback> playbacks,float partial){
   long now=e.level().getGameTime();
   Map<ResourceLocation,Playback> incoming=new HashMap<>();for(var p:playbacks)if(p.remainingTicks()>0)incoming.put(p.channel(),p);
   var states=TRANSITIONS.computeIfAbsent(e,k->new HashMap<>());
   Set<ResourceLocation> channels=new TreeSet<>(Comparator.comparing(ResourceLocation::toString));channels.addAll(states.keySet());channels.addAll(incoming.keySet());
   List<ActionBlend> result=new ArrayList<>();
   for(var channel:channels){
    var state=states.computeIfAbsent(channel,k->new Transition());var next=incoming.get(channel);
    boolean change=!Objects.equals(state.current==null?null:state.current.token(),next==null?null:next.token());
    if(change){state.previous=state.current;state.previousAt=state.lastTick;state.changed=now;state.previousWeight=state.current==null?0:state.currentWeight;}
    state.current=next;
    float duration=5;Clip oldClip=state.previous==null?null:AnimationRuntime.clip(state.previous.clip()).orElse(null);
    boolean oldGrounded=oldClip!=null&&groundedClip(oldClip);
    if(oldGrounded&&e.onGround()&&!e.isInWater()&&e.hurtTime==0&&e.getDeltaMovement().horizontalDistanceSqr()<=.0025)duration=Math.max(5,Math.min(12,oldClip.fadeOutTicks()));
    float progress=smooth(Math.max(0,now-state.changed+partial)/duration);
    float previousDt=Math.max(0,now-state.previousAt)+partial;
    float previousElapsed=state.previous==null?0:state.previous.elapsedTicks()+previousDt;
    float previousRemaining=state.previous==null?0:state.previous.remainingTicks()-previousDt;
    float previousWeight=state.previous==null?0:(1-progress)*state.previousWeight;
    if(state.previous==null||oldClip==null||previousRemaining<=0||oldGrounded&&(!e.onGround()||e.isInWater())){state.previous=null;previousWeight=0;}
    float incomingWeight=next==null?0:progress;
    Clip nextClip=next==null?null:AnimationRuntime.clip(next.clip()).orElse(null);
    if(nextClip!=null&&groundedClip(nextClip)&&(!e.onGround()||e.isInWater()))incomingWeight=0;
    state.currentWeight=incomingWeight;state.lastTick=now;
    if(state.previous!=null||state.current!=null)result.add(new ActionBlend(next,state.previous,incomingWeight,previousWeight,previousElapsed,previousRemaining));
    else states.remove(channel);
   }
   if(states.isEmpty())TRANSITIONS.remove(e);
   return List.copyOf(result);
  }
  private static void appendClipLayers(List<PoseLayer> layers,Playback playback,float elapsed,float remaining,float transitionWeight,String bone){
   if(playback==null||transitionWeight<=0)return;
   var clip=AnimationRuntime.clip(playback.clip()).orElse(null);if(clip==null)return;
   float t=clip.time(elapsed),envelope=clip.weight(elapsed,remaining)*transitionWeight;
   for(var track:clip.tracks())if(track.bone().equals(bone)){
    float weight=envelope*track.weight();if(weight>0)layers.add(new PoseLayer(track.sample(t,clip.loop()),weight,playback.priority()+track.priority(),track.blendMode()));
   }
  }
  private static void appendActionLayers(List<PoseLayer> layers,List<ActionBlend> actions,String bone,float partial){
   for(var action:actions){
    appendClipLayers(layers,action.previous(),action.previousElapsed(),action.previousRemaining(),action.previousWeight(),bone);
    appendClipLayers(layers,action.current(),action.current()==null?0:action.current().elapsedTicks()+partial,action.current()==null?0:action.current().remainingTicks()-partial,action.incomingWeight(),bone);
   }
  }
  private static Pose sampleActions(List<ActionBlend> actions,String bone,float partial){
   List<PoseLayer> layers=new ArrayList<>();appendActionLayers(layers,actions,bone,partial);return WorldLogicAnimations.mix(Pose.ZERO,layers);
  }
  private static void applyActions(Scope scope,Map<String,ModelPart> rig,LivingEntity e,List<ActionBlend> actions,float partial){
   for(var action:actions){
    if(action.previous()!=null&&action.previousWeight()>0){
     var clip=AnimationRuntime.clip(action.previous().clip()).orElse(null);
     if(clip!=null&&(!groundedClip(clip)||e.onGround()&&!e.isInWater()))apply(scope,rig,clip,action.previousElapsed(),action.previousRemaining(),action.previousWeight(),action.previous().priority());
    }
    if(action.current()!=null&&action.incomingWeight()>0){
     var clip=AnimationRuntime.clip(action.current().clip()).orElse(null);
     if(clip!=null&&(!groundedClip(clip)||e.onGround()&&!e.isInWater()))apply(scope,rig,clip,action.current().elapsedTicks()+partial,action.current().remainingTicks()-partial,action.incomingWeight(),action.current().priority());
    }
   }
  }
  private static boolean playerMotionEligible(Player p){
  return p.isAlive()&&p.onGround()&&!p.isSleeping()&&!p.isPassenger()&&!p.isFallFlying()&&!p.isInWater()&&!p.isInLava()&&!p.onClimbable()&&!TreeDescentSync.clientGripping(p);
 }
 private static boolean playerAirEligible(Player p){
  return p.isAlive()&&!p.onGround()&&!p.isSleeping()&&!p.isPassenger()&&!p.isFallFlying()&&!p.isInWater()&&!p.isInLava()&&!p.onClimbable()&&!TreeDescentSync.clientGripping(p);
 }
 private static PlayerMotion motion(Player p){
  var state=PLAYER_MOTION.computeIfAbsent(p,k->new PlayerMotion());
  if(state.tick!=p.tickCount){
   state.previousPitch=state.pitch;state.previousRoll=state.roll;state.previousTwist=state.twist;state.previousVertical=state.lastVertical;
   boolean grounded=p.onGround();Vec3 position=p.position();
   if(state.tick>=0){
    if(state.wasOnGround&&!grounded){state.airborneAt=p.tickCount;state.jumpAt=p.getDeltaMovement().y>.08?p.tickCount:-1;state.landedAt=-1;}
    else if(!state.wasOnGround&&grounded){state.landedAt=p.tickCount;state.landingStrength=clamp(Math.abs(state.lastVertical)*1.8f,.25f,1f);state.airborneAt=-1;}
   }else if(!grounded)state.airborneAt=p.tickCount;
   if(state.landedAt>=0&&p.tickCount-state.landedAt>8)state.landedAt=-1;
   if(state.position!=null&&p.tickCount>state.tick&&p.tickCount-state.tick<=2){
    Vec3 velocity=position.subtract(state.position),acceleration=velocity.subtract(state.velocity);
    double yaw=Math.toRadians(p.getYRot());
    Vec3 forward=new Vec3(-Math.sin(yaw),0,Math.cos(yaw)),right=new Vec3(Math.cos(yaw),0,Math.sin(yaw));
    float targetPitch=clamp((float)-acceleration.dot(forward)*4.0f,-.20f,.20f);
    float targetRoll=clamp((float)-acceleration.dot(right)*3.2f,-.16f,.16f);
    float targetTwist=clamp(-wrapDegrees(p.getYRot()-state.yaw)*.0035f,-.14f,.14f);
    state.pitch+=(targetPitch-state.pitch)*.34f;state.roll+=(targetRoll-state.roll)*.34f;state.twist+=(targetTwist-state.twist)*.30f;
    state.velocity=velocity;
   }else{
    state.pitch*=.55f;state.roll*=.55f;state.twist*=.55f;state.velocity=Vec3.ZERO;
   }
   state.position=position;state.yaw=p.getYRot();state.tick=p.tickCount;state.lastVertical=(float)p.getDeltaMovement().y;state.wasOnGround=grounded;
    if(!state.handsInitialized){state.mainStack=p.getMainHandItem().copy();state.offStack=p.getOffhandItem().copy();state.handsInitialized=true;}
    else{
     if(!ItemStack.isSameItemSameComponents(state.mainStack,p.getMainHandItem())){state.mainSwapAt=p.tickCount;state.mainStack=p.getMainHandItem().copy();}
     if(!ItemStack.isSameItemSameComponents(state.offStack,p.getOffhandItem())){state.offSwapAt=p.tickCount;state.offStack=p.getOffhandItem().copy();}
    }
    boolean using=p.isUsingItem()&&!p.getUseItem().isEmpty();
    if(using){
     UseAnim current=p.getUseItem().getUseAnimation();InteractionHand hand=p.getUsedItemHand();
     if(!state.wasUsing||current!=state.lastUseAnim||hand!=state.lastUseHand){
      state.useStoppedAt=-1;state.lastUseAnim=current;state.lastUseHand=hand;state.lastUseStack=p.getUseItem().copy();
     }
     state.useElapsedAtStop=p.getTicksUsingItem();
    }else if(state.wasUsing)state.useStoppedAt=p.tickCount;
    state.wasUsing=using;
    if(!using&&state.useStoppedAt>=0&&p.tickCount-state.useStoppedAt>4)state.useStoppedAt=-1;
    state.previousSwimWeight=state.swimWeight;
    float swimTarget=p.isInWater()?(p.isSwimming()?1f:.22f):0f;
    state.swimWeight+=(swimTarget-state.swimWeight)*.42f;
    state.previousClimbWeight=state.climbWeight;
    float climbTarget=p.onClimbable()&&!p.isInWater()?1f:0f;
    state.climbWeight+=(climbTarget-state.climbWeight)*.45f;
    state.previousMapWeight=state.mapWeight;
    float mapTarget=p.getMainHandItem().is(Items.FILLED_MAP)||p.getOffhandItem().is(Items.FILLED_MAP)?1f:0f;
    state.mapWeight+=(mapTarget-state.mapWeight)*.45f;
  }
  return state;
 }
 private static Inertia inertia(Player p,float partial){
  var s=motion(p);float t=clamp(partial,0,1);
  return new Inertia(mix(s.previousPitch,s.pitch,t),mix(s.previousRoll,s.roll,t),mix(s.previousTwist,s.twist,t));
 }
 private static float verticalVelocity(Player p,float partial){var s=motion(p);return mix(s.previousVertical,s.lastVertical,clamp(partial,0,1));}
 private static float swimWeight(Player p,float partial){var s=motion(p);return mix(s.previousSwimWeight,s.swimWeight,clamp(partial,0,1));}
 private static float climbWeight(Player p,float partial){var s=motion(p);return mix(s.previousClimbWeight,s.climbWeight,clamp(partial,0,1));}
 private static float mapWeight(Player p,float partial){var s=motion(p);return mix(s.previousMapWeight,s.mapWeight,clamp(partial,0,1));}
 private static float agePhase(float age,float seed,int length){
  float value=(age+seed*3.1f)%length;if(value<0)value+=length;return value/length;
 }
 private static float playerMove(Player p,float partial){
  float animation=clamp(p.walkAnimation.speed(partial),0,1);
  float physical=clamp((float)p.getDeltaMovement().horizontalDistance()*5f,0,1);
  return Math.max(animation,physical);
 }
 private static Pose sampleLoop(ResourceLocation id,String bone,float phase){
  var clip=AnimationRuntime.clip(id).orElse(null);if(clip==null)return Pose.ZERO;
  float tick=clip.time(phase*clip.lengthTicks());
  for(var track:clip.tracks())if(track.bone().equals(bone))return track.sample(tick,clip.loop());
  return Pose.ZERO;
 }
 private static Pose playerLocomotionPose(Player p,String bone,float partial){
  float age=p.tickCount+partial,seed=(p.getUUID().getLeastSignificantBits()&1023)*.031f;
  float move=playerMove(p,partial);var weights=WorldLogicAnimations.locomotionWeights(PLAYER_PROFILE,move);
  float idle=1-weights.total(),phase=WorldLogicAnimations.locomotionPhase(p.walkAnimation.position(partial));
  Pose pose=Pose.ZERO;
  pose=add(pose,sampleLoop(PLAYER_IDLE,bone,agePhase(age,seed,PLAYER_IDLE_TICKS)),idle);
  pose=add(pose,sampleLoop(PLAYER_WALK,bone,phase),weights.walk());
  pose=add(pose,sampleLoop(PLAYER_RUN,bone,phase),weights.run());
  return pose;
 }
 private static Pose crouchPose(String bone){
  return switch(bone){
   case "body"->rot(.025f,0,0);
   case "head"->rot(-.010f,0,0);
   case "left_arm"->rot(-.025f,0,.012f);
   case "right_arm"->rot(-.025f,0,-.012f);
   case "main_hand"->rot(-.018f,0,.010f);
   case "off_hand"->rot(-.018f,0,-.010f);
   default->Pose.ZERO;
  };
 }
 private static float airWeight(Player p,float partial){
  var s=motion(p);if(s.airborneAt<0)return 0;
  return smooth((p.tickCount-s.airborneAt+partial)/2.5f);
 }
 private static float landingWeight(Player p,float partial){
  var s=motion(p);if(s.landedAt<0)return 0;
  return (1-smooth((p.tickCount-s.landedAt+partial)/6f))*s.landingStrength;
 }
 private static Pose airPose(Player p,String bone,float partial){
  float vy=verticalVelocity(p,partial),fall=smooth((.10f-vy)/.55f);
  var s=motion(p);float takeoff=s.jumpAt<0?0:1-smooth((p.tickCount-s.jumpAt+partial)/3f);
  float bodyPitch=mix(-.045f,.065f,fall)-.025f*takeoff;
  float side=bone.equals("left_arm")||bone.equals("left_leg")||bone.equals("off_hand")?-1:1;
  return switch(bone){
   case "body"->new Pose(0,.08f+.08f*fall,0,bodyPitch,0,.008f*(float)Math.sin((p.tickCount+partial)*.4),0,0,0);
   case "head"->rot(-bodyPitch*.45f,0,-.004f*fall);
   case "left_arm","right_arm"->rot(-.20f+.04f*fall,0,side*.09f);
   case "left_leg","right_leg"->rot(.14f+.10f*fall,0,side*.015f);
   case "main_hand","off_hand"->rot(-.08f-.03f*fall-.05f*takeoff,0,side*.04f);
   default->Pose.ZERO;
  };
 }
 private static Pose landingPose(Player p,String bone,float partial){
  float weight=landingWeight(p,partial);if(weight<=0)return Pose.ZERO;
  float side=bone.equals("left_arm")||bone.equals("left_leg")||bone.equals("off_hand")?-1:1;
  return switch(bone){
   case "body"->new Pose(0,.48f,0,.055f,0,0,0,-.012f,0);
   case "head"->rot(-.025f,0,0);
   case "left_arm","right_arm"->rot(.10f,0,side*.055f);
   case "left_leg","right_leg"->rot(.18f,0,0);
   case "main_hand","off_hand"->rot(.075f,0,side*.035f);
   default->Pose.ZERO;
  };
 }
 private static void applyAirPose(Scope scope,Map<String,ModelPart> rig,Player p,float partial,float strength){
  float weight=airWeight(p,partial)*strength;if(weight<=0)return;
  for(String bone:List.of("body","head","left_arm","right_arm","left_leg","right_leg"))scope.apply(rig.get(bone),airPose(p,bone,partial),weight);
 }
 private static void applyLandingPose(Scope scope,Map<String,ModelPart> rig,Player p,float partial,float strength){
  float weight=landingWeight(p,partial)*strength;if(weight<=0)return;
  for(String bone:List.of("body","head","left_arm","right_arm","left_leg","right_leg"))scope.apply(rig.get(bone),landingPose(p,bone,partial),weight);
 }
 private static String handBone(InteractionHand hand){return hand==InteractionHand.MAIN_HAND?"main_hand":"off_hand";}
  private static String armBone(Player p,InteractionHand hand){
   boolean main=hand==InteractionHand.MAIN_HAND,left=(p.getMainArm()==HumanoidArm.LEFT)==main;return left?"left_arm":"right_arm";
  }
  private static UseState useState(Player p,float partial){
   var s=motion(p);
   if(p.isUsingItem()&&!p.getUseItem().isEmpty()){
    float elapsed=p.getTicksUsingItem()+partial;
    return new UseState(p.getUseItem().getUseAnimation(),p.getUsedItemHand(),p.getUseItem(),elapsed,PlayerAnimationMath.fadeIn(elapsed,3));
   }
   if(s.useStoppedAt>=0){
    float age=p.tickCount-s.useStoppedAt+partial;
    float weight=PlayerAnimationMath.fadeOut(age,4);
    if(weight>0)return new UseState(s.lastUseAnim,s.lastUseHand,s.lastUseStack,s.useElapsedAtStop+age,weight);
   }
   return null;
  }
  private static void addUsePose(List<PoseLayer> layers,Player p,String bone,float partial){
   UseState state=useState(p,partial);if(state==null||state.weight()<=0)return;
   UseAnim use=state.animation();InteractionHand hand=state.hand();String arm=armBone(p,hand),held=handBone(hand);
   String support=arm.equals("left_arm")?"right_arm":"left_arm";
   String supportHand=hand==InteractionHand.MAIN_HAND?"off_hand":"main_hand";
   float side=hand==InteractionHand.MAIN_HAND?1:-1,elapsed=state.elapsed(),weight=state.weight();
   float pulse=(float)Math.sin(elapsed*.55f);
   switch(use){
    case EAT,DRINK->{
     if(bone.equals(arm))layers.add(new PoseLayer(rot(-.40f-.055f*pulse,0,side*.11f),weight,60,BlendMode.OVERRIDE));
     if(bone.equals(held))layers.add(new PoseLayer(rot(-.16f-.035f*pulse,0,side*.055f),weight,61,BlendMode.ADDITIVE));
     if(bone.equals("head"))layers.add(new PoseLayer(rot(.035f,0,0),weight,55,BlendMode.ADDITIVE));
     if(bone.equals("body"))layers.add(new PoseLayer(rot(.014f,0,0),weight,55,BlendMode.ADDITIVE));
    }
    case BLOCK->{
     boolean shield=state.stack().is(Items.SHIELD);
     if(bone.equals(arm))layers.add(new PoseLayer(rot(shield?-.58f:-.46f,0,side*(shield?.16f:.11f)),weight,60,BlendMode.OVERRIDE));
     if(bone.equals(held))layers.add(new PoseLayer(rot(-.10f,0,side*.05f),weight,61,BlendMode.ADDITIVE));
     if(bone.equals("body"))layers.add(new PoseLayer(rot(0,side*(shield?.055f:.035f),0),weight,55,BlendMode.ADDITIVE));
     if(bone.equals("head"))layers.add(new PoseLayer(rot(-.012f,0,0),weight,55,BlendMode.ADDITIVE));
    }
    case BOW,SPEAR,CROSSBOW->{
     float duration=use==UseAnim.BOW?20:use==UseAnim.SPEAR?10:25;
     float draw=PlayerAnimationMath.charge(elapsed,duration);
     float mainAngle=use==UseAnim.BOW?-.52f-.20f*draw:use==UseAnim.SPEAR?-.55f-.23f*draw:-.50f-.18f*draw;
     float supportAngle=use==UseAnim.BOW?-.62f-.10f*draw:use==UseAnim.SPEAR?-.24f:-.62f-.12f*draw;
     if(bone.equals(arm))layers.add(new PoseLayer(rot(mainAngle,0,side*.075f),weight,60,BlendMode.OVERRIDE));
     if(bone.equals(support))layers.add(new PoseLayer(rot(supportAngle,0,-side*.07f),weight,60,BlendMode.OVERRIDE));
     if(bone.equals(held))layers.add(new PoseLayer(rot(-.09f-.035f*draw,0,side*.025f),weight,61,BlendMode.ADDITIVE));
     if(bone.equals(supportHand))layers.add(new PoseLayer(rot(-.055f,0,-side*.02f),weight,61,BlendMode.ADDITIVE));
     if(bone.equals("body"))layers.add(new PoseLayer(rot(-.018f,0,side*.055f),weight,55,BlendMode.ADDITIVE));
     if(bone.equals("head"))layers.add(new PoseLayer(rot(-.014f,0,0),weight,55,BlendMode.ADDITIVE));
    }
    case SPYGLASS,TOOT_HORN->{
     if(bone.equals(arm))layers.add(new PoseLayer(rot(-.72f,0,side*.10f),weight,60,BlendMode.OVERRIDE));
     if(bone.equals(held))layers.add(new PoseLayer(rot(-.19f,0,side*.05f),weight,61,BlendMode.ADDITIVE));
     if(bone.equals("head"))layers.add(new PoseLayer(rot(-.04f,0,0),weight,55,BlendMode.ADDITIVE));
    }
    case BRUSH->{
     if(bone.equals(arm))layers.add(new PoseLayer(rot(-.38f-.09f*(float)Math.sin(elapsed*.7f),0,side*.06f),weight,60,BlendMode.OVERRIDE));
     if(bone.equals(held))layers.add(new PoseLayer(rot(-.11f,0,side*.03f),weight,61,BlendMode.ADDITIVE));
    }
    default->{}
   }
  }
  private static void addMapPose(List<PoseLayer> layers,Player p,String bone,float partial){
   float weight=mapWeight(p,partial);if(weight<=.001f)return;
   if(bone.equals("left_arm"))layers.add(new PoseLayer(rot(-.42f,0,.22f),weight,50,BlendMode.OVERRIDE));
   if(bone.equals("right_arm"))layers.add(new PoseLayer(rot(-.42f,0,-.22f),weight,50,BlendMode.OVERRIDE));
   if(bone.equals("head"))layers.add(new PoseLayer(rot(.03f,0,0),weight,45,BlendMode.ADDITIVE));
   if(bone.equals("body"))layers.add(new PoseLayer(rot(.015f,0,0),weight,45,BlendMode.ADDITIVE));
   if(bone.equals("main_hand"))layers.add(new PoseLayer(rot(-.10f,0,.04f),weight,51,BlendMode.ADDITIVE));
   if(bone.equals("off_hand"))layers.add(new PoseLayer(rot(-.10f,0,-.04f),weight,51,BlendMode.ADDITIVE));
  }
  private static void addCrawlPose(List<PoseLayer> layers,Player p,String bone,float partial){
   float phase=p.walkAnimation.position(partial)*.6662f,swing=(float)Math.sin(phase);
   switch(bone){
    case "body"->layers.add(new PoseLayer(rot(.14f+.012f*Math.abs(swing),0,0),1,45,BlendMode.OVERRIDE));
    case "head"->layers.add(new PoseLayer(rot(-.045f,0,0),1,46,BlendMode.ADDITIVE));
    case "left_arm"->layers.add(new PoseLayer(rot(-.16f+.12f*swing,0,.06f),1,45,BlendMode.OVERRIDE));
    case "right_arm"->layers.add(new PoseLayer(rot(-.16f-.12f*swing,0,-.06f),1,45,BlendMode.OVERRIDE));
    case "left_leg"->layers.add(new PoseLayer(rot(.24f-.20f*swing,0,.01f),1,45,BlendMode.OVERRIDE));
    case "right_leg"->layers.add(new PoseLayer(rot(.24f+.20f*swing,0,-.01f),1,45,BlendMode.OVERRIDE));
    default->{}
   }
  }
  private static void addSwimPose(List<PoseLayer> layers,Player p,String bone,float partial){
   float weight=swimWeight(p,partial);if(weight<=.001f)return;
   float phase=(p.tickCount+partial)*.26f,stroke=(float)Math.sin(phase),move=playerMove(p,partial);
   Pose pose=switch(bone){
    case "body"->rot(.012f*move,0,.018f*stroke);
    case "head"->rot(-.018f*move,0,-.008f*stroke);
    case "left_arm"->rot(.035f*stroke,0,.014f);
    case "right_arm"->rot(-.035f*stroke,0,-.014f);
    case "left_leg"->rot(-.025f*stroke,0,0);
    case "right_leg"->rot(.025f*stroke,0,0);
    case "main_hand"->rot(.018f*stroke,0,.01f);
    case "off_hand"->rot(-.018f*stroke,0,-.01f);
    default->Pose.ZERO;
   };
   if(!pose.equals(Pose.ZERO))layers.add(new PoseLayer(pose,weight,25,BlendMode.ADDITIVE));
  }
  private static void addClimbPose(List<PoseLayer> layers,Player p,String bone,float partial){
   float weight=climbWeight(p,partial);if(weight<=.001f)return;
   float phase=(p.tickCount+partial)*.30f,swing=(float)Math.sin(phase);
   switch(bone){
    case "body"->layers.add(new PoseLayer(rot(.10f,0,0),weight,48,BlendMode.ADDITIVE));
    case "head"->layers.add(new PoseLayer(rot(-.025f,0,0),weight,48,BlendMode.ADDITIVE));
    case "left_arm"->layers.add(new PoseLayer(rot(-.58f+.16f*swing,0,.045f),weight,50,BlendMode.OVERRIDE));
    case "right_arm"->layers.add(new PoseLayer(rot(-.58f-.16f*swing,0,-.045f),weight,50,BlendMode.OVERRIDE));
    case "left_leg"->layers.add(new PoseLayer(rot(.27f-.19f*swing,0,0),weight,50,BlendMode.OVERRIDE));
    case "right_leg"->layers.add(new PoseLayer(rot(.27f+.19f*swing,0,0),weight,50,BlendMode.OVERRIDE));
    case "main_hand","off_hand"->layers.add(new PoseLayer(rot(-.06f,0,0),weight,51,BlendMode.ADDITIVE));
    default->{}
   }
  }
  private static void addGlidePose(List<PoseLayer> layers,Player p,String bone,float partial){
   if(!p.isFallFlying())return;
   float phase=(p.tickCount+partial)*.12f,bank=(float)Math.sin(phase)*.018f;
   switch(bone){
    case "body"->layers.add(new PoseLayer(rot(-.025f,0,bank),1,28,BlendMode.ADDITIVE));
    case "head"->layers.add(new PoseLayer(rot(.012f,0,-bank*.35f),1,28,BlendMode.ADDITIVE));
    case "left_arm"->layers.add(new PoseLayer(rot(-.025f,0,.025f),1,28,BlendMode.ADDITIVE));
    case "right_arm"->layers.add(new PoseLayer(rot(-.025f,0,-.025f),1,28,BlendMode.ADDITIVE));
    case "left_leg","right_leg"->layers.add(new PoseLayer(rot(.018f,0,0),1,28,BlendMode.ADDITIVE));
    default->{}
   }
  }
  private static void addAttackPose(List<PoseLayer> layers,Player p,String bone,float partial){
   float swing=p.getAttackAnim(partial);if(swing<=0)return;float side=p.getMainArm()==HumanoidArm.LEFT?-1:1;
   if(bone.equals("body"))layers.add(new PoseLayer(rot(0,side*.045f*swing,0),swing,35,BlendMode.ADDITIVE));
   if(bone.equals("head"))layers.add(new PoseLayer(rot(0,-side*.018f*swing,0),swing,35,BlendMode.ADDITIVE));
  }
  private static void addSwapPose(List<PoseLayer> layers,Player p,String bone,float partial){
   var s=motion(p);
   float mainAge=p.tickCount-s.mainSwapAt+partial,offAge=p.tickCount-s.offSwapAt+partial;
   float main=s.mainSwapAt<0?0:PlayerAnimationMath.fadeIn(mainAge,2)*PlayerAnimationMath.fadeOut(mainAge-2,6);
   float off=s.offSwapAt<0?0:PlayerAnimationMath.fadeIn(offAge,2)*PlayerAnimationMath.fadeOut(offAge-2,6);
   if(bone.equals("main_hand")&&main>0)layers.add(new PoseLayer(rot(-.12f,0,.06f),main,65,BlendMode.ADDITIVE));
   if(bone.equals("off_hand")&&off>0)layers.add(new PoseLayer(rot(-.12f,0,-.06f),off,65,BlendMode.ADDITIVE));
   if(bone.equals(armBone(p,InteractionHand.MAIN_HAND))&&main>0)layers.add(new PoseLayer(rot(-.10f,0,.05f),main,64,BlendMode.ADDITIVE));
   if(bone.equals(armBone(p,InteractionHand.OFF_HAND))&&off>0)layers.add(new PoseLayer(rot(-.10f,0,-.05f),off,64,BlendMode.ADDITIVE));
  }
  private static Optional<Pose> samplePlayerMotion(Player p,String bone,float partial,List<ActionBlend> actions){
   List<PoseLayer> layers=new ArrayList<>();boolean crawling=p.getPose()==net.minecraft.world.entity.Pose.SWIMMING&&!p.isInWater();
   if(p.hurtTime==0){
    if(playerMotionEligible(p)&&!crawling){
     layers.add(new PoseLayer(playerLocomotionPose(p,bone,partial),1,10,BlendMode.ADDITIVE));
     if(bone.equals("body")||bone.equals("head")||bone.equals("left_arm")||bone.equals("right_arm")||bone.equals("main_hand")||bone.equals("off_hand")){
      float move=playerMove(p,partial);Inertia i=inertia(p,partial);
      Pose lag=switch(bone){
       case "body"->new Pose(0,0,0,i.pitch(),i.twist(),i.roll(),0,0,0);
       case "head"->new Pose(0,0,0,-i.pitch()*.38f,-i.twist()*.68f,-i.roll()*.42f,0,0,0);
       case "left_arm"->rot(0,0,i.roll()*.10f);
       case "right_arm"->rot(0,0,-i.roll()*.10f);
       case "main_hand"->new Pose(0,0,0,i.pitch()*.32f,i.twist()*.50f,i.roll()*.30f,0,0,0);
       case "off_hand"->new Pose(0,0,0,i.pitch()*.32f,i.twist()*.50f,-i.roll()*.30f,0,0,0);
       default->Pose.ZERO;
      };
      layers.add(new PoseLayer(lag,Math.min(1,move+.15f),20,BlendMode.ADDITIVE));
     }
     if(p.isCrouching())layers.add(new PoseLayer(crouchPose(bone),.7f,30,BlendMode.ADDITIVE));
     float landing=landingWeight(p,partial);if(landing>0)layers.add(new PoseLayer(landingPose(p,bone,partial),landing,45,BlendMode.OVERRIDE));
    }else if(playerAirEligible(p)){
     float air=airWeight(p,partial);if(air>0)layers.add(new PoseLayer(airPose(p,bone,partial),air,40,BlendMode.OVERRIDE));
    }
    if(crawling)addCrawlPose(layers,p,bone,partial);
    if(p.isInWater())addSwimPose(layers,p,bone,partial);
    if(p.onClimbable())addClimbPose(layers,p,bone,partial);
    if(p.isFallFlying())addGlidePose(layers,p,bone,partial);
    addMapPose(layers,p,bone,partial);
    addUsePose(layers,p,bone,partial);
    addAttackPose(layers,p,bone,partial);
    addSwapPose(layers,p,bone,partial);
   }
   appendActionLayers(layers,actions,bone,partial);
   Pose result=WorldLogicAnimations.mix(Pose.ZERO,layers);
   return result.equals(Pose.ZERO)?Optional.empty():Optional.of(result);
  }
  private static void animalAmbient(Scope scope,Map<String,ModelPart> rig,LivingEntity e,float age,float seed,float move,float phase,float strength){
  float calm=1-move;
  float breath=((float)Math.sin(age*.085f+seed)*.006f+(float)Math.sin(age*.17f+seed*1.7f)*.0015f)*calm;
  float bob=(float)Math.sin(phase*(Math.PI*4)+seed)*.075f*move;
  float bodyPitch=(float)Math.sin(phase*(Math.PI*2)+seed)*.015f*move+(float)Math.sin(age*.13f+seed)*.004f*calm;
  float bodyRoll=(float)Math.sin(phase*(Math.PI*2)+seed*1.3f)*.012f*move+(float)Math.sin(age*.057f+seed*1.4f)*.006f*calm;
  scope.apply(rig.get("body"),new Pose(0,bob-(float)Math.sin(age*.085f+seed)*.035f*calm,0,bodyPitch,0,bodyRoll,0,breath,0),strength);
  float headPitch=-bodyPitch*.42f+(float)Math.sin(age*.16f+seed*1.7f)*.018f*calm;
  float headYaw=(float)Math.sin(age*.047f+seed*2.1f)*.035f*calm+(float)Math.sin(phase*(Math.PI*2)+seed)*.006f*move;
  float headRoll=-bodyRoll*.45f+(float)Math.sin(age*.071f+seed*.8f)*.010f*calm;
  scope.apply(rig.get("head"),rot(headPitch,headYaw,headRoll),strength);
  scope.apply(rig.get("tail"),rot((float)Math.sin(age*.09f+seed*2.3f)*.018f*calm,(float)Math.sin(phase*(Math.PI*2)-.6f+seed)*(.035f+.055f*move)+(float)Math.sin(age*.11f+seed*1.1f)*.022f*calm,(float)Math.sin(age*.075f+seed)*.012f*calm),strength);
  float shift=(float)Math.sin(age*.06f+seed)*.012f*calm;
  scope.apply(rig.get("left_front_leg"),rot(shift,0,0),strength);
  scope.apply(rig.get("right_front_leg"),rot(-shift*.65f,0,0),strength);
  scope.apply(rig.get("left_hind_leg"),rot(-shift*.45f,0,0),strength);
  scope.apply(rig.get("right_hind_leg"),rot(shift*.35f,0,0),strength);
 }
 private static Pose add(Pose a,Pose b,float weight){return a.additive(b,weight);}
  /** Called once after vanilla setupAnim. No persistent modification of renderer model parts. */
 public static Scope render(LivingEntity e,EntityModel<?> model,float partial){
   if(!e.isAlive()||e instanceof Player p&&TreeDescentSync.clientGripping(p))return EMPTY;
   var binder=RIGS.get(e.getType());Map<String,ModelPart> rig;
   try{rig=binder==null?(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("minecraft")?nativeRig(model):Map.of()):Objects.requireNonNull(binder.apply(model));}
   catch(RuntimeException ex){if(REPORTED.add(e.getType()))org.slf4j.LoggerFactory.getLogger("WorldLogic").warn("Animation rig binding failed for {}",e.getType(),ex);return EMPTY;}
   if(rig.isEmpty())return EMPTY;
   var scope=new Scope();float age=e.tickCount+partial,seed=(e.getUUID().getLeastSignificantBits()&1023)*.031f;
   float move=clamp(e.walkAnimation.speed(partial),0,1),phase=WorldLogicAnimations.locomotionPhase(e.walkAnimation.position(partial));
   var actions=transitions(e,AnimationRuntime.playbacks(e),partial);
   if(e instanceof Player player){
    for(var entry:rig.entrySet())samplePlayerMotion(player,entry.getKey(),partial,actions).ifPresent(pose->scope.apply(entry.getValue(),pose,1,0,BlendMode.ADDITIVE));
   }else if(e.hurtTime==0&&!e.isInWater()&&e.onGround()&&!(e instanceof Wolf w&&w.isInSittingPose())){
    float strength=1;
    var locomotion=AnimationRuntime.locomotion(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
    if(locomotion.isPresent()){
     var profile=locomotion.get();var weights=WorldLogicAnimations.locomotionWeights(profile,move);
     motionLoop(scope,rig,profile.walk(),phase,weights.walk()*strength);
     if(profile.run().isPresent())motionLoop(scope,rig,profile.run().get(),phase,weights.run()*strength);
     strength*=1-weights.total();
    }
    animalAmbient(scope,rig,e,age,seed,move,phase,strength);
   }
   if(!(e instanceof Player))applyActions(scope,rig,e,actions,partial);
   scope.flush();ground(scope,rig,e);
   if(!scope.saved.isEmpty()&&model instanceof PlayerModel<?> m){copy(scope,m.leftSleeve,m.leftArm);copy(scope,m.rightSleeve,m.rightArm);copy(scope,m.leftPants,m.leftLeg);copy(scope,m.rightPants,m.rightLeg);copy(scope,m.jacket,m.body);copy(scope,m.hat,m.head);}
   return scope;
  }
  private static void motionLoop(Scope scope,Map<String,ModelPart> rig,ResourceLocation id,float phase,float weight){
   if(weight<=0)return;AnimationRuntime.clip(id).ifPresent(clip->{float tick=clip.time(phase*clip.lengthTicks());for(var track:clip.tracks())scope.apply(rig.get(track.bone()),track.sample(tick,clip.loop()),weight*track.weight(),track.priority(),track.blendMode());});
  }
  private static void copy(Scope scope,ModelPart target,ModelPart source){scope.saved.computeIfAbsent(target,Saved::capture);target.copyFrom(source);}
}
