package dev.minemods.worldlogic;
/** Pure deterministic utility scoring; no navigation or world queries. 0..100 input states. */
final class FaunaDecision{
 private FaunaDecision(){}
 enum Need{FOOD,REST,SOCIAL,HOME,EXPLORE}
 record Scores(double food,double rest,double social,double home,double explore){
  double score(Need n){return switch(n){case FOOD->food;case REST->rest;case SOCIAL->social;case HOME->home;case EXPLORE->explore;};}
  Need best(boolean foodAvailable,boolean restAvailable,boolean socialAvailable,boolean homeAvailable){
   Need best=Need.EXPLORE;double value=explore;
   for(Need n:Need.values()){
    if(n==Need.FOOD&&!foodAvailable||n==Need.REST&&!restAvailable||n==Need.SOCIAL&&!socialAvailable||n==Need.HOME&&!homeAvailable)continue;
    if(score(n)>value){best=n;value=score(n);}
   }return best;
  }
 }
 static double clamp(double x){return Math.max(0,Math.min(100,x));}
 static Scores evaluate(int hunger,int fatigue,boolean offCycle,double caution,double distanceToGroup,double distanceToHome,boolean bonded,boolean young){
  double h=clamp(hunger),f=clamp(fatigue);
  double food=h*h/100.0;
  double rest=clamp(f*f/115.0+(offCycle?25:0)-Math.max(0,h-65)*.6);
  double social=clamp(distanceToGroup*3+(bonded?14:0)+(young?20:0));
  double home=clamp(distanceToHome*1.6+caution*10);
  return new Scores(food,rest,social,home,12+caution*4);
 }
}
