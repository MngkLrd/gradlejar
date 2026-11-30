package dev.minemods.worldlogic;

/** Small deterministic transition curves shared by player pose layers and server regression checks. */
public final class PlayerAnimationMath {
 private PlayerAnimationMath(){}
 public static float smooth(float value){
  if(!Float.isFinite(value))return 0;
  float t=Math.max(0,Math.min(1,value));
  return t*t*(3f-2f*t);
 }
 public static float fadeIn(float elapsed,float duration){
  if(!Float.isFinite(elapsed))return 0;
  if(!Float.isFinite(duration)||duration<=0)return 1;
  return smooth(elapsed/duration);
 }
 public static float fadeOut(float elapsed,float duration){
  if(!Float.isFinite(elapsed))return 0;
  if(!Float.isFinite(duration)||duration<=0)return elapsed<=0?1:0;
  return 1f-smooth(elapsed/duration);
 }
 public static float charge(float elapsed,float duration){return fadeIn(elapsed,duration);}
}
