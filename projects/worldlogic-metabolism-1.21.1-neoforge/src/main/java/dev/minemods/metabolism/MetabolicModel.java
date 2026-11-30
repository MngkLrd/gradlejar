package dev.minemods.metabolism;

import java.util.Arrays;

/** Game-calibrated nutrient requirements per 24,000 ticks, not clinical measurements. */
public final class MetabolicModel {
 public static final String[] KEYS={"protein","fat","carb","fiber","vitamin_a","vitamin_c","vitamin_b12","iron","calcium","magnesium"};
 public static final double[] DAILY={65,70,250,25,900,90,2.4,12,900,320};
 public static final double FAST_MAX=1800,FAT_MAX=30000,STOMACH_MAX=1800;
 public static final int N=KEYS.length;
 public static final double GAME_DAY_SECONDS=1200, BASE_DIGEST_KCAL_PER_SECOND=5.0;
 private static final double[] BUFFER_DAYS={1.5,2,1.25,1.5,12,4,30,12,14,5};
 public record Meal(double kcal,double[] nutrients,double toxin,double absorption) {
  public Meal { nutrients=nutrients.clone(); if(nutrients.length!=N)throw new IllegalArgumentException("nutrients"); }
  @Override public double[] nutrients(){return nutrients.clone();}
 }
 public static final class State {
  public double fast=1350,reserve=21000,stomach=0,queuedEnergy=0,toxin=0,absorption=1,burn=90,activity=0,unknown=0,observedSeconds=0;
  public final double[] stores=new double[N],pending=new double[N],baseline=new double[N];
  public State(){Arrays.fill(stores,1);Arrays.fill(baseline,1);}
  public static final int HISTORY=7;
  public final double[] historyIntake=new double[HISTORY],historyBurn=new double[HISTORY],historyQuality=new double[HISTORY];
  public int historyCount,daySeconds,drinkCooldown;
  public double overload,lastInstant,lastDigest;
  // Transient public Trauma physiology, never persisted or owned by Metabolism.
  public double digestiveFunction=1,hepaticFunction=1;
  public boolean organInputsAvailable;
  public void organInputs(boolean available,double digestive,double hepatic){organInputsAvailable=available&&Double.isFinite(digestive)&&Double.isFinite(hepatic)&&digestive>=0&&digestive<=1&&hepatic>=0&&hepatic<=1;digestiveFunction=organInputsAvailable?digestive:1;hepaticFunction=organInputsAvailable?hepatic:1;}
  public double fullness(){return clamp(stomach/STOMACH_MAX,0,1);}
  public double restScore(int foodLevel){return clamp(Math.min(Math.min(quality(),energy()/.75),clamp(foodLevel/20.0,0,1))*hydrationFactor()*(1-.65*toxin)*(1-.45*overload),0,1);}
  public int restSeconds(int foodLevel){double v=restScore(foodLevel);return v>=.90?3:v>=.75?5:v>=.50?7:v>=.25?10:12;}
  public double restRate(int foodLevel){return 100.0/restSeconds(foodLevel);}
  public double mealComfort(){return clamp(1-.55*overload-.35*Math.max(0,(fullness()-.75)/.25),.2,1);}
  public double dayIntake,dayBurn,dayQuality,water=-1,salts=-1,bodyC=-1;
  public double tissueFactor(){return clamp(recovery()*(.35+.65*Math.min(1,adequacy(0)))*(.4+.6*Math.min(1,adequacy(5))),.1,1);}
  public double boneFactor(){return clamp(recovery()*(.3+.7*Math.min(1,adequacy(8))),.1,1);}
  public double bloodFactor(){return clamp(recovery()*(.3+.7*Math.min(1,Math.min(adequacy(7),adequacy(6)))),.1,1);}
  public double fractureThresholdFactor(){return .65+.35*Math.min(1,adequacy(8));}
  public double physicalFactor(){return .5+.5*Math.min(1,adequacy(7));}
  public double hydrationFactor(){return water<0?1:clamp((.55+.45*water/100)*(salts<0?1:1-.35*Math.abs(salts-50)/50),.3,1);}
  public double thermalCost(){return bodyC<0?1:1+clamp(Math.abs(bodyC-37)-.5,0,5)*.09;}
  public double trend(int i){return observedSeconds<60?0:adequacy(i)-baseline[i];}
  public int deficient(){int count=0;for(int i=0;i<N;i++)if(adequacy(i)<.6)count++;return count;}
  public int critical(){int count=0;for(int i=0;i<N;i++)if(adequacy(i)<.25)count++;return count;}
  public double fastHours(){return fast/Math.max(1,burn);}
  public double totalHours(){return (fast+.85*reserve)/Math.max(1,burn);}
  public double digestiveHours(){return stomach/Math.max(.01,digestionRate())/50;}
  /** Critical-energy rescue is available only while real food is queued; it never creates calories. */
  public double emergencyRecoveryFactor(){
   if(stomach<=1e-8||queuedEnergy<=1e-8)return 0;
   double t=clamp((.55-energy())/.20,0,1);return t*t*(3-2*t);
  }
  /** Mechanical digestion uses organ function, stomach comfort and fiber once. Hydration/toxins belong to absorption. */
  public double digestionRate(){
   double normal=BASE_DIGEST_KCAL_PER_SECOND*digestiveFunction*mealComfort()*(.7+.3*Math.min(1,adequacy(3)));
   double rescue=emergencyRecoveryFactor();
   return normal+(Math.max(normal,BASE_DIGEST_KCAL_PER_SECOND*.90)-normal)*rescue;
  }
  public double adequacy(int i){return clamp(stores[i],0,1.5);}
  public double quality(){double sum=0,min=1;for(int i=0;i<N;i++){double v=Math.min(1,adequacy(i));sum+=v;min=Math.min(min,v);}return .65*sum/N+.35*min;}
  public double energy(){return clamp(.75*fast/FAST_MAX+.25*reserve/FAT_MAX,0,1);}
  public double recovery(){return clamp((.35+.65*quality())*(.45+.55*energy())*(1-.65*toxin),.1,1);}
  public double resistance(){return clamp((.5+.5*quality())*(1-.5*toxin),.1,1);}
  /** Hydration and toxins affect absorption once. Emergency processing preserves the food's intrinsic absorption rating. */
  public double absorptionEfficiency(){
   double normal=clamp(absorption*(.65+.35*hydrationFactor())*(.75+.25*(1-toxin)),.15,1);
   double rescue=emergencyRecoveryFactor(),floor=Math.max(.15,absorption*.78);
   return normal+(Math.max(normal,floor)-normal)*rescue;
  }
 }
 /** Admin food refill is not an increase in body fat or a foreign medical cure. */
 public static void restoreNutrition(State s,boolean clearDisorders){
  s.fast=FAST_MAX;s.stomach=0;s.queuedEnergy=0;s.absorption=1;s.overload=0;s.lastInstant=0;s.lastDigest=0;
  Arrays.fill(s.stores,1);Arrays.fill(s.pending,0);Arrays.fill(s.baseline,1);
  if(clearDisorders){s.toxin=0;s.drinkCooldown=0;}
 }
 public static double clamp(double x,double lo,double hi){return Double.isFinite(x)?Math.max(lo,Math.min(hi,x)):lo;}
 public static double ingest(State s,Meal m,boolean known){
  double kcal=clamp(m.kcal,0,10000),room=Math.max(0,STOMACH_MAX-s.stomach),accepted=Math.min(kcal,room),ratio=kcal>0?accepted/kcal:0;
  double old=s.stomach;s.stomach+=accepted;s.queuedEnergy+=accepted;s.dayIntake+=accepted;
  s.overload=clamp(s.overload+Math.max(0,kcal-accepted)/STOMACH_MAX+Math.max(0,s.fullness()-.78)*accepted/350,0,1);
  if(s.stomach>0)s.absorption=clamp((s.absorption*old+clamp(m.absorption,.15,1)*accepted)/s.stomach,.15,1);
  for(int i=0;i<N;i++)s.pending[i]=clamp(s.pending[i]+clamp(m.nutrients[i],0,DAILY[i]*4)/DAILY[i]*ratio,0,8);
  s.toxin=clamp(s.toxin+clamp(m.toxin,0,1),0,1);
  if(!known)s.unknown=Math.min(999,s.unknown+1);
  return accepted;
 }
 public record Intake(double acceptedKcal,double quickKcal,double requestedPoints){}
 /** A small carbohydrate-dependent fraction leaves the digestion queue immediately; no duplicated calories. */
 public static Intake consume(State s,Meal meal,boolean known){
  double accepted=ingest(s,meal,known);
  if(accepted<=0)return new Intake(0,0,0);
  double carbShare=clamp(meal.nutrients[2]*4/Math.max(1,meal.kcal),0,1);
  double quickRaw=Math.min(s.queuedEnergy,accepted*(.08+.22*carbShare)*s.digestiveFunction);
  double quick=quickRaw*s.absorptionEfficiency();
  s.queuedEnergy-=quickRaw;
  deposit(s,quick);
  double points=clamp((accepted*.012*s.digestiveFunction+quick*.065)*s.mealComfort()*(1-.8*s.toxin),0,8);
  return new Intake(accepted,quick,points);
 }
 private static void deposit(State s,double kcal){
  double fast=s.fast+kcal;
  if(fast>FAST_MAX){s.reserve=clamp(s.reserve+(fast-FAST_MAX)*.8,0,FAT_MAX);fast=FAST_MAX;}
  s.fast=clamp(fast,0,FAST_MAX);
 }
 /** A non-caloric short-term relief bonus, not a second water budget. */
 public static double waterBoost(State s,int volumeMb,double risk,double salt){
  if(volumeMb<=0||volumeMb>10000||!Double.isFinite(risk)||risk< -1||risk>1||!Double.isFinite(salt)||salt< -1||s.drinkCooldown>0)return 0;
  s.drinkCooldown=15;
  double quality=(1-.7*(risk<0?.5:risk))*(salt<0?.7:clamp(1-salt/20,.1,1));
  return clamp(2*Math.min(1.5,volumeMb/250.0)*quality,0,3);
 }
 public static double digestionPoints(State s,double absorbed,boolean resting){
  return clamp(absorbed*.32*(resting?1:.40)*(1-.5*s.toxin),0,1.8);
 }
 /** Exactly one real second at 20 TPS = 0.02 in-game hours. Offline time does not advance. Returns actually assimilated kcal. */
 public static double tick(State s,double intensity){
  if(s.drinkCooldown>0)s.drinkCooldown--;s.overload=clamp(s.overload-.003,0,1);
  s.activity=clamp(intensity,0,1);s.burn=(90+230*s.activity)*s.thermalCost();
  double digested=Math.min(s.stomach,s.digestionRate()),fraction=s.stomach>0?digested/s.stomach:0;
  double kcal=s.queuedEnergy*fraction*s.absorptionEfficiency();s.queuedEnergy*=1-fraction;s.stomach-=digested;
  for(int i=0;i<N;i++){
   double transfer=s.pending[i]*fraction;s.pending[i]-=transfer;
   s.baseline[i]+=(s.stores[i]-s.baseline[i])/GAME_DAY_SECONDS;
   s.stores[i]=clamp(s.stores[i]+transfer*s.absorptionEfficiency()/BUFFER_DAYS[i]-1.0/(GAME_DAY_SECONDS*BUFFER_DAYS[i]),0,1.5);
  }
  s.observedSeconds=Math.min(GAME_DAY_SECONDS,s.observedSeconds+1);
  if(s.stomach<=1e-8){s.stomach=0;s.queuedEnergy=0;s.absorption=1;Arrays.fill(s.pending,0);}
  double use=s.burn/50.0;s.dayBurn+=use;s.dayQuality+=s.quality();
  double fatFuel=Math.min(s.reserve*.85,use*(.55-.4*s.activity));s.reserve-=fatFuel/.85;
  double fast=s.fast+kcal-(use-fatFuel);
  if(fast>FAST_MAX){s.reserve=clamp(s.reserve+(fast-FAST_MAX)*.8,0,FAT_MAX);fast=FAST_MAX;}
  if(fast<0){double fromFat=Math.min(s.reserve,-fast/0.85);s.reserve-=fromFat;fast+=fromFat*.85;}
  s.fast=clamp(fast,0,FAST_MAX);s.toxin=clamp(s.toxin-.00035*s.hepaticFunction,0,1);
  if(++s.daySeconds>=1200){for(int i=State.HISTORY-1;i>0;i--){s.historyIntake[i]=s.historyIntake[i-1];s.historyBurn[i]=s.historyBurn[i-1];s.historyQuality[i]=s.historyQuality[i-1];}s.historyIntake[0]=s.dayIntake;s.historyBurn[0]=s.dayBurn;s.historyQuality[0]=s.dayQuality/s.daySeconds;s.historyCount=Math.min(State.HISTORY,s.historyCount+1);s.daySeconds=0;s.dayIntake=0;s.dayBurn=0;s.dayQuality=0;}
  return kcal;
 }
 private MetabolicModel(){}
}
