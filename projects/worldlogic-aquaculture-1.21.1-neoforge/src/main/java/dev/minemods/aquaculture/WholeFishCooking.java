package dev.minemods.aquaculture;
import dev.minemods.aquaculture.api.AquaApi;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.food.FoodProperties;
import java.util.*;

public final class WholeFishCooking {
 private WholeFishCooking(){}
 static Species rawSpecies(ItemStack stack){
  for(Species s:Species.ALL)if(stack.is(Aquaculture.RAW.get(s.id()).get()))return s;
  return null;
 }
 static Species cookedSpecies(ItemStack stack){
  for(Species s:Species.ALL)if(stack.is(Aquaculture.COOKED_WHOLE.get(s.id()).get()))return s;
  return null;
 }
 public static Species species(ItemStack stack){Species s=rawSpecies(stack);return s!=null?s:cookedSpecies(stack);}
 static int cookedGrams(ItemStack stack,Species s){
  if(!stack.is(Aquaculture.COOKED_WHOLE.get(s.id()).get()))return 0;
  var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
  var mass=FishMass.read(tag,s);if(mass.isEmpty()||!stack.has(DataComponents.FOOD))return 0;
  int grams=tag.getInt("wl_cooked_edible_grams");
  return grams>=1&&grams<=320&&grams<=Math.floor(mass.getAsDouble()*1000+1e-8)?grams:0;
 }
 public static Optional<AquaApi.FoodPortion> describe(ItemStack stack){
  Species s=cookedSpecies(stack);if(s==null)return Optional.empty();
  int g=cookedGrams(stack,s);return g>0?Optional.of(new AquaApi.FoodPortion(s.id(),g,AquaApi.Preparation.COOKED)):Optional.empty();
 }
 static ItemStack example(Species s){
  ItemStack st=new ItemStack(Aquaculture.RAW.get(s.id()).get());
  var tag=new CompoundTag();tag.putDouble(FishMass.KG,s.minKg());FishMass.mark(tag);
  tag.putString("wl_fish_species",s.id());tag.putDouble("wl_fish_length_m",s.adultLength()*Math.cbrt(s.minKg()/s.maxKg()));tag.putInt("wl_fish_age_years",s.maturityYears());st.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));return st;
 }
 static ItemStack cook(ItemStack raw,Species s){
  if(s==null||rawSpecies(raw)!=s)return ItemStack.EMPTY;
  ItemStack one=raw.copyWithCount(1);int rawGrams=FishPortions.edibleGrams(one,s);if(rawGrams<1)return ItemStack.EMPTY;
  var tag=one.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
  var mass=FishMass.read(tag,s);if(mass.isEmpty())return ItemStack.EMPTY;
  int cooked=Math.max(1,rawGrams*4/5);tag.putDouble(FishMass.KG,Math.max(cooked/1000.0,mass.getAsDouble()*.8));FishMass.mark(tag);tag.putInt("wl_cooked_edible_grams",cooked);
  ItemStack out=new ItemStack(Aquaculture.COOKED_WHOLE.get(s.id()).get());out.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
  out.set(DataComponents.FOOD,new FoodProperties.Builder().nutrition(Math.max(1,(int)Math.ceil(cooked*.05))).saturationModifier(.6f).build());return out;
 }
}
