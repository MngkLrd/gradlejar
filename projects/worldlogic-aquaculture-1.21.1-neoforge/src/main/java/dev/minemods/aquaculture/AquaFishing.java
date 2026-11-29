package dev.minemods.aquaculture;
import dev.minemods.worldlogic.api.WorldLogicApi;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import java.util.Comparator;
public final class AquaFishing {
 private AquaFishing(){}
 static Vec3 center(Fish f){return f.position().add(0,Math.min(.2,f.getBbHeight()*.5),0);}
 static Vec3 submergedHook(ServerLevel l,FishingHook hook){
  for(double d:new double[]{0,.25,.5,1.0}){Vec3 p=hook.position().add(0,-d,0);if(Aquaculture.water(l,BlockPos.containing(p)))return p;}return null;
 }
 static boolean eligible(ServerLevel l,Fish f,Vec3 hook){
  return f.isAlive()&&f.level()==l&&Aquaculture.species(f)!=null&&FishWater.contact(f)&&!f.ecologyPanic()
   &&center(f).distanceToSqr(hook)<=9&&FishEcology.clearWaterPath(l,center(f),hook);
 }
 static Fish nearest(ServerLevel l,FishingHook hook){
  Vec3 p=submergedHook(l,hook);if(p==null)return null;
  return l.getEntitiesOfClass(Fish.class,hook.getBoundingBox().inflate(3),f->eligible(l,f,p)).stream().min(Comparator.comparingDouble(f->center(f).distanceToSqr(p))).orElse(null);
 }
 public static boolean reelHooked(FishingHook hook,Fish fish){
  if(!(hook.level() instanceof ServerLevel l)||hook.getPlayerOwner()==null)return false;
  Player player=hook.getPlayerOwner();
  if(!player.isAlive()||player.distanceToSqr(hook)>1024||fish.distanceToSqr(hook)>9||!FishWater.contact(fish))return false;
  return capture(l,fish,player,hook.position());
 }
 static boolean capture(ServerLevel l,Fish fish,Player player,Vec3 dropPos){
  Species s=Aquaculture.species(fish);
  if(s==null||!fish.isAlive()||fish.isRemoved()||fish.level()!=l||player.level()!=l)return false;
  var drop=new ItemEntity(l,dropPos.x,dropPos.y,dropPos.z,Aquaculture.catchStack(fish,s));
  Vec3 delta=player.position().add(0,.5,0).subtract(dropPos);
  drop.setDeltaMovement(delta.scale(.10).add(0,.08*Math.sqrt(delta.length()),0));
  if(!l.addFreshEntity(drop))return false;
  var profile=WorldLogicApi.waterProfile(l,fish.blockPosition());
  AquaEcologyData.get(l).harvest(fish.blockPosition(),profile.kind(),s,l.getGameTime());fish.discard();return true;
 }
 static void onFished(ItemFishedEvent event){
  var hook=event.getHookEntity();if(!(hook.level() instanceof ServerLevel l)||hook.getPlayerOwner()==null||!l.dimension().equals(net.minecraft.world.level.Level.OVERWORLD))return;
  event.setCanceled(true);event.damageRodBy(1);Fish f=nearest(l,hook);
  if(f==null||!capture(l,f,hook.getPlayerOwner(),hook.position()))hook.getPlayerOwner().displayClientMessage(Component.translatable("aquaculture.fishing.empty"),true);
 }
 static boolean handEligible(Fish fish,Species s,Player p){
  return !fish.getPersistentData().getBoolean("wl_juvenile")&&fish.visualLength(s)<=.25f&&p.distanceToSqr(fish)<=2.25&&FishWater.contact(fish)&&!fish.ecologyPanic();
 }
 static boolean bait(ServerLevel l,Fish fish,Species s){
  if(fish.ecologyPanic()||FishFeeding.satiety(fish,l.getGameTime())>=75)return false;
  Vec3 here=center(fish),best=null;double distance=25;
  for(FishingHook hook:l.getEntitiesOfClass(FishingHook.class,fish.getBoundingBox().inflate(5))){
   if(hook.getPlayerOwner()==null)continue;Vec3 p=submergedHook(l,hook);if(p==null)continue;
   double d=here.distanceToSqr(p);if(d<distance&&FishEcology.clearWaterPath(l,here,p)){best=p;distance=d;}
  }
  if(best==null)return false;
  FishEcology.steer(l,fish,best,.12);fish.getPersistentData().putString("wl_fish_activity","investigating_hook");return true;
 }
}
