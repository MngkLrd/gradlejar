package dev.minemods.aquaculture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class SpearSkewer {
 private SpearSkewer(){}
 public static List<ItemStack> contents(ItemStack spear){
  return spear.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY).stream().filter(s->!s.isEmpty()).limit(3).map(ItemStack::copy).toList();
 }
 static void write(ItemStack spear,List<ItemStack> fish){
  if(fish.isEmpty())spear.remove(DataComponents.CONTAINER);else spear.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(fish));
 }
 static boolean load(ItemStack spear,ItemStack raw){
  Species s=WholeFishCooking.rawSpecies(raw);
  if(!spear.is(Aquaculture.STONE_SPEAR.get())||s==null||FishPortions.edibleGrams(raw,s)<1)return false;
  var list=new ArrayList<>(contents(spear));if(list.size()>=3)return false;
  list.add(raw.copyWithCount(1));write(spear,list);raw.shrink(1);reset(spear);return true;
 }
 static ItemStack unload(ItemStack spear){
  var list=new ArrayList<>(contents(spear));if(list.isEmpty())return ItemStack.EMPTY;
  ItemStack fish=list.removeLast();write(spear,list);reset(spear);return fish;
 }
 static void reset(ItemStack spear){
  var t=spear.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();t.remove("wl_roast_ticks");t.remove("wl_roast_last");spear.set(DataComponents.CUSTOM_DATA,CustomData.of(t));
 }
 static boolean heat(Level l,Player p){
  Vec3 eye=p.getEyePosition(),dir=p.getLookAngle();
  for(double d=.5;d<=2.4;d+=.15){
   BlockPos q=BlockPos.containing(eye.add(dir.scale(d)));if(!l.hasChunkAt(q))return false;
   if(!l.getFluidState(q).isEmpty())return false;
   var b=l.getBlockState(q);
   if(b.is(BlockTags.FIRE)||CampfireBlock.isLitCampfire(b))return true;
   if(!l.hasChunkAt(q.below()))return false;
   var below=l.getBlockState(q.below());
   if(d>=.8&&b.getCollisionShape(l,q).isEmpty()&&(below.is(BlockTags.FIRE)||CampfireBlock.isLitCampfire(below)))return true;
   if(!b.getCollisionShape(l,q).isEmpty())return false;
  }
  return false;
 }
 static int progress(ItemStack spear){return spear.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt("wl_roast_ticks");}
 static boolean heatTick(ItemStack spear,long now){
  var list=new ArrayList<>(contents(spear));if(list.isEmpty()||list.stream().noneMatch(s->WholeFishCooking.rawSpecies(s)!=null))return false;
  var tag=spear.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
  if(tag.contains("wl_roast_last")&&tag.getLong("wl_roast_last")==now)return false;
  int ticks=tag.contains("wl_roast_last")&&tag.getLong("wl_roast_last")==now-1?tag.getInt("wl_roast_ticks")+1:1;
  tag.putLong("wl_roast_last",now);tag.putInt("wl_roast_ticks",ticks);spear.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
  if(ticks<300)return false;
  for(int i=0;i<list.size();i++){ItemStack fish=list.get(i);Species s=WholeFishCooking.rawSpecies(fish);if(s!=null){ItemStack cooked=WholeFishCooking.cook(fish,s);if(!cooked.isEmpty())list.set(i,cooked);}}
  write(spear,list);reset(spear);return true;
 }
}
