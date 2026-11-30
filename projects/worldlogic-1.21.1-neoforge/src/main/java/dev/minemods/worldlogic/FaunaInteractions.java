package dev.minemods.worldlogic;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import dev.minemods.worldlogic.api.WorldLogicFauna.*;
import dev.minemods.worldlogic.mixin.MobGoalsAccess;

/** Local, bounded social interactions. No strong references to entities in shared memory. */
public final class FaunaInteractions{
 private FaunaInteractions(){}
 private static final Map<ResourceLocation,InteractionProfile> PROFILES=new ConcurrentHashMap<>();
 private static final Map<PathfinderMob,State> STATES=new WeakHashMap<>();
 static final String DEFEAT="worldlogic_fauna_yield_until",CONTEST="worldlogic_fauna_contest_after";
 private static final int HUNT_RANGE=24;
 private static final class State{
  UUID prey,child,threat,rival;long huntUntil,guardUntil,rivalUntil,next;boolean defenseTarget,contestWinner;
 }
 private static State state(PathfinderMob m){return STATES.computeIfAbsent(m,k->new State());}
 public static void register(ResourceLocation id,InteractionProfile p){
  if(id.getNamespace().equals("minecraft")||id.getNamespace().equals("worldlogic")||FaunaRuntime.profile(id).isEmpty())throw new IllegalArgumentException("Addon registered profile required");
  if(PROFILES.putIfAbsent(id,Objects.requireNonNull(p))!=null)throw new IllegalArgumentException("Duplicate interactions "+id);
 }
 static InteractionProfile settings(PathfinderMob m){
  var custom=PROFILES.get(FaunaBehavior.id(m));if(custom!=null)return custom;
  var t=m.getType();
  if(t==EntityType.WOLF)return new InteractionProfile(true,4,Defense.DEFEND,false);
  if(t==EntityType.FOX)return new InteractionProfile(false,1,Defense.ESCORT,false);
  if(t==EntityType.COW||t==EntityType.SHEEP||t==EntityType.PIG)return new InteractionProfile(false,1,Defense.ESCORT,true);
  if(t==EntityType.CHICKEN)return new InteractionProfile(false,1,Defense.ESCORT,false);
  return new InteractionProfile(false,1,Defense.ESCORT,false);
 }
 static boolean adult(PathfinderMob m){
  var p=FaunaRuntime.profile(m);
  return p!=null&&m.isAlive()&&!FaunaRuntime.managed(m)&&FaunaRuntime.stage(m,p)==LifeStage.ADULT&&m.getHealth()>=m.getMaxHealth()*.6;
 }
 static boolean active(PathfinderMob m){return m.level() instanceof ServerLevel l&&FaunaRuntime.active(l)&&FaunaRuntime.profile(m)!=null&&!FaunaRuntime.managed(m)&&m.isAlive();}
 static LivingEntity living(ServerLevel l,UUID id){return id!=null&&l.getEntity(id) instanceof LivingEntity e&&e.isAlive()?e:null;}
 static boolean ownChild(PathfinderMob parent,PathfinderMob child){
  return child.getType()==parent.getType()&&FaunaRuntime.profile(child)!=null&&FaunaRuntime.stage(child,FaunaRuntime.profile(child))==LifeStage.JUVENILE&&
   (FaunaSocial.relation(child,FaunaBehavior.PARENT).filter(parent.getUUID()::equals).isPresent()||FaunaSocial.relation(child,FaunaSocial.SIRE).filter(parent.getUUID()::equals).isPresent());
 }
 static boolean validThreat(PathfinderMob parent,LivingEntity attacker){
  return attacker!=null&&attacker.isAlive()&&attacker!=parent&&attacker.level()==parent.level()&&parent.distanceToSqr(attacker)<=HUNT_RANGE*HUNT_RANGE&&
   !(attacker instanceof Player p&&(p.isCreative()||p.isSpectator()));
 }
 static boolean defending(PathfinderMob m,LivingEntity target){
  var s=STATES.get(m);return target!=null&&s!=null&&s.defenseTarget&&s.threat!=null&&s.threat.equals(target.getUUID())&&s.guardUntil>m.level().getGameTime();
 }
 static boolean guarding(PathfinderMob m){var s=STATES.get(m);return s!=null&&s.guardUntil>m.level().getGameTime();}
 static boolean defeated(PathfinderMob m,long now){return m.getPersistentData().getLong(DEFEAT)>now;}
 static boolean rivalEligible(PathfinderMob a,PathfinderMob b,long now){
  return a!=b&&a.getType()==b.getType()&&adult(a)&&adult(b)&&settings(a).rivalry()&&settings(b).rivalry()&&
   FaunaSocial.sex(a)==Sex.MALE&&FaunaSocial.sex(b)==Sex.MALE&&a.getTarget()==null&&b.getTarget()==null&&!Ecology.panicked(a,now)&&!Ecology.panicked(b,now)&&FaunaRuntime.hunger(a)<60&&FaunaRuntime.hunger(b)<60&&
   FaunaSocial.fatigue(a)<65&&FaunaSocial.fatigue(b)<65&&!defeated(a,now)&&!defeated(b,now)&&!guarding(a)&&!guarding(b);
 }
 static double contestStrength(PathfinderMob m){return FaunaSocial.rank(m)+20*m.getHealth()/Math.max(1,m.getMaxHealth())-FaunaSocial.fatigue(m)*.2-FaunaRuntime.hunger(m)*.15;}
 static PathfinderMob winner(PathfinderMob a,PathfinderMob b){double x=contestStrength(a),y=contestStrength(b);return x>y||x==y&&a.getUUID().compareTo(b.getUUID())<0?a:b;}
 static boolean claim(PathfinderMob a,PathfinderMob b,long now){
  if(!rivalEligible(a,b,now)||a.distanceToSqr(b)>36||a.getTarget()!=null||b.getTarget()!=null||!a.hasLineOfSight(b))return false;
  var x=state(a);var y=state(b);
  if(x.rivalUntil>now||y.rivalUntil>now||a.getPersistentData().getLong(CONTEST)>now||b.getPersistentData().getLong(CONTEST)>now)return false;
  var victor=winner(a,b);x.rival=b.getUUID();y.rival=a.getUUID();x.contestWinner=victor==a;y.contestWinner=victor==b;
  x.rivalUntil=now+100;y.rivalUntil=now+100;
  a.getPersistentData().putLong(CONTEST,now+2400);b.getPersistentData().putLong(CONTEST,now+2400);
  return true;
 }
 static void finishContest(PathfinderMob a,PathfinderMob b,long now){
  var x=STATES.get(a);var y=STATES.get(b);
  if(x==null||y==null||x.rival==null||!x.rival.equals(b.getUUID())||y.rival==null||!y.rival.equals(a.getUUID())||x.rivalUntil<=now||y.rivalUntil<=now)return;
  var loser=x.contestWinner?b:a;
  loser.getPersistentData().putLong(DEFEAT,now+FaunaRuntime.DAY/2);
  x.rivalUntil=0;y.rivalUntil=0;x.rival=null;y.rival=null;
 }
 public static void damage(LivingDamageEvent.Post e){
  if(e.getNewDamage()<=0||!(e.getEntity() instanceof PathfinderMob child)||!(child.level() instanceof ServerLevel l)||!active(child))return;
  var source=e.getSource().getEntity();
  FaunaBehavior.alarm(child,source==null?child.position().add(1,0,0):source.position(),l);
  if(!(source instanceof LivingEntity attacker)||!attacker.isAlive())return;
  for(String key:List.of(FaunaBehavior.PARENT,FaunaSocial.SIRE)){
   var id=FaunaSocial.relation(child,key).orElse(null);
   if(!(living(l,id) instanceof PathfinderMob parent)||!active(parent)||!adult(parent)||!ownChild(parent,child)||parent.distanceToSqr(child)>16*16||!validThreat(parent,attacker)||settings(parent).defense()==Defense.NONE)continue;
   var s=state(parent);
   if(s.defenseTarget&&parent.getTarget()!=null&&!parent.getTarget().getUUID().equals(attacker.getUUID()))continue;
   s.child=child.getUUID();s.threat=attacker.getUUID();s.guardUntil=l.getGameTime()+160;
   // The actual damage alarm above has already alerted the juvenile.
   // Defensive intent is separate from food targets; never commandeer a different fight.
   if(settings(parent).defense()==Defense.DEFEND&&parent.getTarget()==null&&parent.hasLineOfSight(attacker)&&parent.distanceToSqr(attacker)<=64){
    s.defenseTarget=true;parent.setTarget(attacker);
    if(parent.getTarget()!=attacker)s.defenseTarget=false;
   }
  }
 }
 static void tick(PathfinderMob m,ServerLevel l){
  var s=STATES.get(m);if(s==null)return;long now=l.getGameTime();
  if(s.defenseTarget){
   var target=m.getTarget();var attacker=living(l,s.threat);var child=living(l,s.child);
   if(now>=s.guardUntil||!validThreat(m,attacker)||child==null||m.distanceToSqr(child)>16*16||target!=attacker||m.getHealth()<m.getMaxHealth()*.5){
    if(target!=null&&s.threat!=null&&s.threat.equals(target.getUUID())&&m.getLastHurtByMob()!=target)m.setTarget(null);
    s.defenseTarget=false;s.guardUntil=0;
   }
  }
  if(now>=s.huntUntil){s.prey=null;}
  if(now>=s.rivalUntil){s.rival=null;}
 }
 static boolean hunting(PathfinderMob m,LivingEntity prey){var s=STATES.get(m);return s!=null&&s.prey!=null&&s.prey.equals(prey.getUUID())&&s.huntUntil>m.level().getGameTime();}
 static boolean canJoin(PathfinderMob hunter,PathfinderMob ally,LivingEntity prey){
  return hunter!=ally&&hunter.getType()==ally.getType()&&settings(hunter).packHunting()&&settings(ally).packHunting()&&active(ally)&&
    FaunaRuntime.canHunt(hunter,prey)&&ally.getTarget()==prey&&hunting(ally,prey)&&hunter.distanceToSqr(ally)<=16*16&&hunter.hasLineOfSight(ally)&&hunter.hasLineOfSight(prey);
 }
 static int[] shares(int total,int members){
  if(total<0||members<1)throw new IllegalArgumentException();int[] out=new int[members];for(int i=0;i<members;i++)out[i]=total/members+(i<total%members?1:0);return out;
 }
 static void feedKill(PathfinderMob killer,LivingEntity prey,ServerLevel l){
  var candidates=new ArrayList<PathfinderMob>();candidates.add(killer);
  if(settings(killer).packHunting()){
   int max=settings(killer).maxPack();
   var nearby=l.getEntitiesOfClass(PathfinderMob.class,killer.getBoundingBox().inflate(12,5,12),a->a!=killer&&a.getType()==killer.getType()&&active(a)&&hunting(a,prey)&&a.getTarget()==prey&&a.distanceToSqr(prey)<=144);
   nearby.sort(Comparator.comparingDouble(a->a.distanceToSqr(prey)));
   for(var a:nearby){if(candidates.size()>=max)break;candidates.add(a);}
  }
  int[] portions=shares(65,candidates.size());
  for(int i=0;i<candidates.size();i++){var a=candidates.get(i);if(!FaunaResources.usesActualFood(a))FaunaRuntime.feed(a,portions[i]);var s=STATES.get(a);if(s!=null){s.prey=null;s.huntUntil=0;}if(a.getTarget()==prey)a.setTarget(null);}
 }
 static void install(PathfinderMob m){
  var p=FaunaRuntime.profile(m);var settings=settings(m);var access=(MobGoalsAccess)m;
  if(settings.packHunting()&&!p.prey().isEmpty()){
   access.worldlogic$targets().addGoal(3,new HuntGoal(m));
   access.worldlogic$goals().addGoal(2,new FlankGoal(m));
  }
  if(settings.defense()!=Defense.NONE)access.worldlogic$goals().addGoal(2,new GuardGoal(m));
  if(settings.rivalry())access.worldlogic$goals().addGoal(3,new RivalGoal(m));
 }
 public static Optional<InteractionSnapshot> snapshot(PathfinderMob m){
  if(!(m.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||FaunaRuntime.profile(m)==null)return Optional.empty();
  long now=l.getGameTime();var s=STATES.get(m);
  return Optional.of(new InteractionSnapshot(settings(m),s!=null&&s.huntUntil>now?Optional.ofNullable(s.prey):Optional.empty(),s!=null&&s.guardUntil>now?Optional.ofNullable(s.child):Optional.empty(),s!=null&&s.rivalUntil>now?Optional.ofNullable(s.rival):Optional.empty(),Math.max(0,m.getPersistentData().getLong(DEFEAT)-now)));
 }
 static final class HuntGoal extends Goal{
  final PathfinderMob m;LivingEntity chosen;long next,until;
  HuntGoal(PathfinderMob m){this.m=m;setFlags(EnumSet.of(Flag.TARGET));}
  @Override public boolean canUse(){
   if(!active(m)||!(m.level() instanceof ServerLevel l)||m.getTarget()!=null||guarding(m)||FaunaRuntime.hunger(m)<45||FaunaSocial.fatigue(m)>75)return false;
   long now=l.getGameTime();if(now<next)return false;next=now+60+m.getRandom().nextInt(30);chosen=null;
   var nearby=l.getEntitiesOfClass(PathfinderMob.class,m.getBoundingBox().inflate(48,12,48),a->a!=m&&a.getType()==m.getType()&&a.getTarget()!=null);
   var members=new HashMap<UUID,Integer>();
   for(var ally:nearby){var prey=ally.getTarget();if(prey!=null&&hunting(ally,prey))members.merge(prey.getUUID(),1,Integer::sum);}
   int n=0;for(var ally:nearby){if(n++>=12)break;var prey=ally.getTarget();if(prey==null||!canJoin(m,ally,prey))continue;
    if(members.getOrDefault(prey.getUUID(),0)<settings(m).maxPack()){chosen=prey;break;}
   }
   if(chosen==null){double best=HUNT_RANGE*HUNT_RANGE;int count=0;for(var prey:l.getEntitiesOfClass(LivingEntity.class,m.getBoundingBox().inflate(HUNT_RANGE,6,HUNT_RANGE),e->FaunaRuntime.canHunt(m,e))){
    if(count++>=24)break;if(members.getOrDefault(prey.getUUID(),0)>=settings(m).maxPack())continue;double score=m.distanceToSqr(prey)*( .65+.35*prey.getHealth()/Math.max(1,prey.getMaxHealth()));if(score<best&&m.hasLineOfSight(prey)){best=score;chosen=prey;}
   }}
   return chosen!=null;
  }
  @Override public void start(){until=m.level().getGameTime()+240;var s=state(m);s.prey=chosen.getUUID();s.huntUntil=until;m.setTarget(chosen);}
  @Override public boolean canContinueToUse(){return active(m)&&chosen!=null&&m.getTarget()==chosen&&!guarding(m)&&m.level().getGameTime()<until&&FaunaSocial.fatigue(m)<85&&FaunaRuntime.canHunt(m,chosen);}
  @Override public void stop(){var s=state(m);if(chosen!=null&&m.getTarget()==chosen&&m.getLastHurtByMob()!=chosen&&!defending(m,chosen))m.setTarget(null);s.prey=null;s.huntUntil=0;chosen=null;}
 }
 /** Short, interruptible lateral approach. Vanilla melee owns the actual attack. */
 static final class FlankGoal extends Goal{
  final PathfinderMob m;LivingEntity prey;Vec3 dest;long next,until;
  FlankGoal(PathfinderMob m){this.m=m;setFlags(EnumSet.of(Flag.MOVE));}
  @Override public boolean canUse(){
   if(!active(m)||!(m.level() instanceof ServerLevel l)||guarding(m))return false;
   var target=m.getTarget();long now=l.getGameTime();
   if(now<next||target==null||!hunting(m,target)||!FaunaRuntime.canHunt(m,target)||m.getLastHurtByMob()==target||m.distanceToSqr(target)<81)return false;
   next=now+120;
   var nearby=l.getEntitiesOfClass(PathfinderMob.class,m.getBoundingBox().inflate(16,5,16),a->a!=m&&a.getType()==m.getType()&&a.getTarget()==target&&hunting(a,target));
   if(nearby.stream().noneMatch(a->a.getUUID().compareTo(m.getUUID())<0))return false;
   Vec3 toward=target.position().subtract(m.position());double horizontal=Math.sqrt(toward.x*toward.x+toward.z*toward.z);if(horizontal<1)return false;
   double side=(m.getUUID().getLeastSignificantBits()&1L)==0?1:-1;
   Vec3 flank=target.position().add(-toward.z/horizontal*side*5,0,toward.x/horizontal*side*5);
   Vec3 best=null;double score=m.position().distanceToSqr(flank);
   for(int i=0;i<5;i++){Vec3 v=LandRandomPos.getPos(m,10,4);if(v==null||!WildHerds.loaded(l,v)||v.distanceToSqr(target.position())<16)continue;double d=v.distanceToSqr(flank);if(d<score){score=d;best=v;}}
   if(best==null)return false;dest=best;prey=target;return true;
  }
  @Override public void start(){until=m.level().getGameTime()+60;m.getNavigation().moveTo(dest.x,dest.y,dest.z,1.12);}
  @Override public boolean canContinueToUse(){return active(m)&&prey!=null&&m.getTarget()==prey&&hunting(m,prey)&&FaunaRuntime.canHunt(m,prey)&&m.distanceToSqr(prey)>36&&!guarding(m)&&m.level().getGameTime()<until&&!m.getNavigation().isDone();}
  @Override public void stop(){m.getNavigation().stop();dest=null;prey=null;}
 }
 static final class GuardGoal extends Goal{
  final PathfinderMob m;Vec3 dest;long next;
  GuardGoal(PathfinderMob m){this.m=m;setFlags(EnumSet.of(Flag.MOVE));}
  @Override public boolean canUse(){
   if(!active(m)||!(m.level() instanceof ServerLevel l)||m.getTarget()!=null||!guarding(m))return false;
   long now=l.getGameTime();if(now<next)return false;next=now+20;var s=state(m);
   if(!(living(l,s.child) instanceof PathfinderMob child)||!ownChild(m,child)||!validThreat(m,living(l,s.threat))||m.distanceToSqr(child)>256)return false;
   var threat=living(l,s.threat);Vec3 away=child.position().subtract(threat.position());if(away.lengthSqr()<.01)return false;
   // Escort to child's safe side, not into the attacker's reach.
   dest=child.position().add(away.normalize().scale(2));return WildHerds.loaded(l,dest)&&m.distanceToSqr(dest)>2;
  }
  @Override public void start(){FaunaBehavior.mode(m,Mode.GUARD);m.getNavigation().moveTo(dest.x,dest.y,dest.z,1.15);}
  @Override public boolean canContinueToUse(){return active(m)&&m.getTarget()==null&&guarding(m)&&!m.getNavigation().isDone();}
  @Override public void stop(){m.getNavigation().stop();FaunaBehavior.stopMode(m,Mode.GUARD);dest=null;}
 }
 static final class RivalGoal extends Goal{
  final PathfinderMob m;PathfinderMob rival;Vec3 dest,startedAt;long next;
  RivalGoal(PathfinderMob m){this.m=m;setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
  @Override public boolean canUse(){
   if(!FaunaBehavior.valid(m)||!(m.level() instanceof ServerLevel l)||!adult(m)||guarding(m)||Ecology.panicked(m,l.getGameTime()))return false;
   long now=l.getGameTime();var s=state(m);
   if(s.rivalUntil<=now){
    if(now<next)return false;next=now+100+m.getRandom().nextInt(60);
    if(!FaunaRuntime.seasonAllows(l,m.blockPosition())||FaunaSocial.sex(m)!=Sex.MALE||defeated(m,now)||m.getPersistentData().getLong(CONTEST)>now)return false;
    boolean female=!l.getEntitiesOfClass(PathfinderMob.class,m.getBoundingBox().inflate(10,4,10),a->a.getType()==m.getType()&&FaunaSocial.sex(a)==Sex.FEMALE&&FaunaRuntime.fertile(a,FaunaRuntime.profile(a))).isEmpty();
    if(!female)return false;
    int n=0;for(var other:l.getEntitiesOfClass(PathfinderMob.class,m.getBoundingBox().inflate(6,3,6),a->a!=m&&a.getType()==m.getType())){
     if(n++>=8)break;if(m.getUUID().compareTo(other.getUUID())<0&&claim(m,other,now))break;
    }
   }
   if(s.rivalUntil<=now||!(living(l,s.rival) instanceof PathfinderMob other)||!rivalEligible(m,other,now)||m.distanceToSqr(other)>64)return false;
   rival=other;
   dest=s.contestWinner?other.position():LandRandomPos.getPosAway(m,8,3,other.position());
   return dest!=null&&WildHerds.loaded(l,dest);
  }
  @Override public void start(){startedAt=m.position();FaunaBehavior.mode(m,Mode.RIVAL);if(state(m).contestWinner)m.getNavigation().stop();else m.getNavigation().moveTo(dest.x,dest.y,dest.z,1.1);}
  @Override public boolean canContinueToUse(){return active(m)&&rival!=null&&rival.isAlive()&&m.getTarget()==null&&!guarding(m)&&!Ecology.panicked(m,m.level().getGameTime())&&state(m).rivalUntil>m.level().getGameTime();}
  @Override public void tick(){
   if(rival==null)return;m.getLookControl().setLookAt(rival,30,30);
   if(!state(m).contestWinner&&startedAt!=null&&m.position().distanceToSqr(startedAt)>=4&&m.distanceToSqr(rival)>=25&&m.getNavigation().isDone())finishContest(m,rival,m.level().getGameTime());
  }
  @Override public void stop(){m.getNavigation().stop();rival=null;dest=null;startedAt=null;FaunaBehavior.stopMode(m,Mode.RIVAL);}
 }
}
