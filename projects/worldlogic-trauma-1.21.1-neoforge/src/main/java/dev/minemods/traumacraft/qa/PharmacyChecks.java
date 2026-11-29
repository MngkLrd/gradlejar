package dev.minemods.traumacraft.qa;
import dev.minemods.traumacraft.content.*;
import dev.minemods.traumacraft.health.*;
import dev.minemods.traumacraft.registry.ModItems;
import dev.minemods.traumacraft.integration.SurfaceWater;
import dev.minemods.traumacraft.api.TraumaApi;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.core.registries.BuiltInRegistries;
import java.util.List;

public final class PharmacyChecks {
 private PharmacyChecks(){}
 private static void check(boolean ok,String label){if(!ok)throw new IllegalStateException("Pharmacy QA: "+label);}
 private static CraftingRecipe recipe(ServerLevel l,String id){return (CraftingRecipe)l.getServer().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("traumacraft",id)).orElseThrow().value();}
 private static void craft(ServerLevel l,String id,Item expected,int count,ItemStack... inputs){
  var grid=CraftingInput.of(inputs.length,1,List.of(inputs));var r=recipe(l,id);
  check(r.matches(grid,l),id+" actual input");var out=r.assemble(grid,l.registryAccess());
  check(out.is(expected)&&out.getCount()==count,id+" exact output");
 }
 private static ItemStack stack(Item i){return new ItemStack(i);}
 private static Item optional(String namespace,String id){return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(namespace,id));}
 public static void verify(ServerPlayer p){
  var l=p.serverLevel();var body=BodyStates.get(p);body.reset();
  var wood=ModItems.WOODEN_BOTTLE.get();var plank=stack(Items.OAK_PLANKS);var empty=ItemStack.EMPTY;
  var grid=CraftingInput.of(3,3,List.of(empty,plank,empty,plank,stack(Items.HONEYCOMB),plank,empty,plank,empty));
  var bottleRecipe=recipe(l,"wooden_bottle");check(bottleRecipe.matches(grid,l)&&bottleRecipe.assemble(grid,l.registryAccess()).is(wood),"wooden bottle exact recipe");
  craft(l,"herbal_extract",ModItems.HERBAL_CHARGE.get(),1,stack(Items.GLASS_BOTTLE),stack(ModItems.CRUSHED_HERBS.get()));
  craft(l,"wooden_herbal_charge",ModItems.WOODEN_HERBAL_CHARGE.get(),1,stack(wood),stack(ModItems.CRUSHED_HERBS.get()));
  craft(l,"sterile_fabric",ModItems.UNSTERILE_FABRIC.get(),2,stack(Items.WHITE_WOOL),stack(Items.STRING),stack(Items.PAPER));
  check(!recipe(l,"sterile_fabric").matches(CraftingInput.of(2,1,List.of(stack(Items.WHITE_WOOL),stack(Items.STRING))),l),"no bandage/sterile recipe collision");
  craft(l,"bandage",ModItems.BANDAGE.get(),2,stack(Items.WHITE_WOOL),stack(Items.STRING));
  craft(l,"tourniquet",ModItems.TOURNIQUET.get(),1,stack(Items.LEATHER),stack(Items.STICK),stack(Items.STRING));
  craft(l,"antiseptic",ModItems.ANTISEPTIC.get(),1,stack(ModItems.CRUSHED_HERBS.get()),stack(Items.HONEYCOMB),stack(Items.PAPER));
  craft(l,"hemostatic_gel",ModItems.HEMOSTATIC_GEL.get(),1,stack(ModItems.ANTISEPTIC.get()),stack(Items.SLIME_BALL),stack(Items.GLASS_BOTTLE));
  craft(l,"wooden_hemostatic_gel",ModItems.WOODEN_HEMOSTATIC_GEL.get(),1,stack(ModItems.ANTISEPTIC.get()),stack(Items.SLIME_BALL),stack(wood));
  craft(l,"medical_polymer",ModItems.MEDICAL_POLYMER.get(),2,stack(Items.SLIME_BALL),stack(Items.HONEYCOMB),stack(Items.STRING));
  for(var extract:List.of(ModItems.HERBAL_EXTRACT.get(),ModItems.WOODEN_HERBAL_EXTRACT.get())){
   craft(l,"medkit",ModItems.MEDKIT.get(),1,stack(ModItems.BANDAGE.get()),stack(ModItems.STERILE_FABRIC.get()),stack(extract));
   craft(l,"analgesic_tablets",ModItems.ANALGESIC_TABLETS.get(),2,stack(extract),stack(Items.SUGAR));
  }
  check(!recipe(l,"medkit").matches(CraftingInput.of(3,1,List.of(stack(ModItems.BANDAGE.get()),stack(ModItems.UNSTERILE_FABRIC.get()),stack(ModItems.WOODEN_HERBAL_CHARGE.get()))),l),"unprocessed supplies rejected");
  var metalGrid=CraftingInput.of(1,3,List.of(stack(Items.IRON_NUGGET),stack(Items.IRON_INGOT),stack(Items.COPPER_INGOT)));
  var metal=recipe(l,"metal_syringe_body");check(metal.matches(metalGrid,l)&&metal.assemble(metalGrid,l.registryAccess()).is(ModItems.METAL_SYRINGE_BODY.get()),"metal syringe");
  for(var needle:List.of(ModItems.SYRINGE_BODY.get(),ModItems.METAL_SYRINGE_BODY.get())){
   var iron=stack(Items.IRON_INGOT);var anti=stack(ModItems.ANTISEPTIC.get());
   var surgical=CraftingInput.of(3,3,List.of(iron,stack(ModItems.MEDICAL_POLYMER.get()),iron,anti,stack(Items.DIAMOND),anti,iron,stack(needle),iron));
   check(recipe(l,"surgical_kit").matches(surgical,l),"both syringe bodies accepted");
  }
  var woven=optional("worldlogic_thermal","woven_fiber");var thread=optional("worldlogic_thermal","plant_thread");var hide=optional("worldlogic_thermal","prepared_hide");var felt=optional("worldlogic_thermal","felt");
  if(woven!=Items.AIR&&thread!=Items.AIR){craft(l,"bandage",ModItems.BANDAGE.get(),2,stack(woven),stack(thread));craft(l,"sterile_fabric",ModItems.UNSTERILE_FABRIC.get(),2,stack(woven),stack(thread),stack(Items.PAPER));craft(l,"rag_dressing",ModItems.RAG_DRESSING.get(),2,stack(woven));}
  if(hide!=Items.AIR&&thread!=Items.AIR)craft(l,"tourniquet",ModItems.TOURNIQUET.get(),1,stack(hide),stack(Items.STICK),stack(thread));
  if(felt!=Items.AIR)craft(l,"splint",ModItems.SPLINT.get(),1,stack(Items.STICK),stack(felt));
  var moss=optional("worldlogicterrain","sphagnum_moss");var aloe=optional("worldlogicterrain","wild_aloe");var oil=optional("worldlogic_thermal","plant_oil");var irish=optional("worldlogicterrain","irish_moss");
  if(moss!=Items.AIR)craft(l,"sphagnum_dressing",ModItems.SPHAGNUM_DRESSING.get(),1,stack(moss),stack(ModItems.RAG_DRESSING.get()));
  if(aloe!=Items.AIR)craft(l,"burn_salve",ModItems.BURN_SALVE.get(),1,stack(aloe),stack(oil==Items.AIR?Items.HONEYCOMB:oil),stack(Items.FLOWER_POT));
  if(irish!=Items.AIR)craft(l,"wooden_hemostatic_gel",ModItems.WOODEN_HEMOSTATIC_GEL.get(),1,stack(ModItems.ANTISEPTIC.get()),stack(irish),stack(wood));
  var arm=BodyPart.LEFT_ARM;var mossRaw=stack(ModItems.SPHAGNUM_DRESSING.get());var mossReady=FieldPreparation.result(mossRaw);
  body.wound(arm,5,WoundKind.CUT);body.setBleeding(arm,2);
  check(!MedicalAction.canApply(p,body,mossRaw,arm),"unprepared moss rejected");
  check(MedicalAction.apply(p,body,mossReady,arm)&&body.bleeding(arm)==1,"moss absorbs one stage");
  check(MedicalAction.apply(p,body,mossReady,arm)&&body.bleeding(arm)==0&&!MedicalAction.canApply(p,body,mossReady,arm),"moss light bleed and healthy rejection");
  var salve=stack(ModItems.BURN_SALVE.get());var cooked=FieldPreparation.result(salve);
  check(!MedicalAction.canApply(p,body,cooked,arm),"no salve for cut");
  body.reset();body.wound(arm,20,WoundKind.BURN);body.stopBleeding(arm);
  check(!MedicalAction.canApply(p,body,salve,arm)&&MedicalAction.canApply(p,body,cooked,arm),"burn ready state");
  float oldHp=body.health(arm);
  check(MedicalAction.apply(p,body,cooked,arm)&&body.health(arm)>oldHp&&body.health(arm)<arm.maximum,"bounded local burn repair");
  check(FieldPreparation.emptyContainer(cooked).is(Items.FLOWER_POT),"salve container return");
  check(FieldPreparation.result(cooked).isEmpty()&&FieldPreparation.waterMb(salve)==0,"no repeated salve preparation");
  var raw=HerbSpecies.powder(HerbSpecies.WILLOW_BARK,1,179);
  check(FieldPreparation.pack(raw,stack(wood)).isEmpty(),"incomplete drying rejected");
  var charge=FieldPreparation.pack(HerbSpecies.powder(HerbSpecies.WILLOW_BARK,1,180),stack(wood));
  var preview=TraumaApi.previewPreparation(charge).orElseThrow();
  check(preview.cleanWaterMb()==250&&preview.ticks()==80&&preview.output().is(ModItems.WOODEN_HERBAL_EXTRACT.get()),"actual public preview");
  preview.output().shrink(1);check(!preview.output().isEmpty(),"defensive output");
  check(FieldPreparation.emptyContainer(preview.output()).is(wood),"wooden container return");
  check(FieldPreparation.emptyContainer(stack(ModItems.WOODEN_HEMOSTATIC_GEL.get())).is(wood),"wooden gel container return");
  check(FieldPreparation.emptyContainer(stack(ModItems.HEMOSTATIC_GEL.get())).is(Items.GLASS_BOTTLE),"glass gel container return");
  check(!FieldPreparation.heat(Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT,false))&&FieldPreparation.heat(Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT,true)),"actual heat state");
  var pos=p.blockPosition().offset(1,1,0);var original=l.getBlockState(pos);
  var main=p.getMainHandItem();var off=p.getOffhandItem();int tick=p.tickCount;boolean sprint=p.isSprinting();
  try{
   body.reset();p.setSprinting(false);p.stopUsingItem();FieldPreparation.cancel(p);
   var fire=Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT,true);l.setBlockAndUpdate(pos,fire);
   p.setItemInHand(InteractionHand.MAIN_HAND,salve.copy());p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
   check(FieldPreparation.start(p,pos),"start real heat preparation");
   p.tickCount=tick+79;FieldPreparation.tick(p);check(!FieldPreparation.ready(p.getMainHandItem()),"cannot finish early");
   p.tickCount=tick+80;FieldPreparation.tick(p);check(FieldPreparation.ready(p.getMainHandItem()),"actual heat-only completion");
   check(!FieldPreparation.start(p,pos),"prepared item cannot repeat");
   if(!net.neoforged.fml.ModList.get().isLoaded("hydration")){
    p.setItemInHand(InteractionHand.MAIN_HAND,charge.copy());p.setItemInHand(InteractionHand.OFF_HAND,PotionContents.createItemStack(Items.POTION,Potions.WATER));
    check(FieldPreparation.start(p,pos),"start brew");l.setBlockAndUpdate(pos,fire.setValue(CampfireBlock.LIT,false));p.tickCount+=80;FieldPreparation.tick(p);
    check(p.getMainHandItem().is(ModItems.WOODEN_HERBAL_CHARGE.get())&&p.getOffhandItem().is(Items.POTION),"cold fire cancellation no debit");
    l.setBlockAndUpdate(pos,fire);check(FieldPreparation.start(p,pos),"restart brew");
    p.tickCount+=80;FieldPreparation.tick(p);
    check(p.getMainHandItem().is(ModItems.WOODEN_HERBAL_EXTRACT.get())&&HerbSpecies.read(p.getMainHandItem())==HerbSpecies.WILLOW_BARK&&p.getOffhandItem().is(Items.GLASS_BOTTLE),"actual brew preserves species and spends one water bottle");
    check(!FieldPreparation.start(p,pos),"cannot brew finished extract");
    p.setItemInHand(InteractionHand.MAIN_HAND,stack(ModItems.UNSTERILE_FABRIC.get()));
    check(!FieldPreparation.start(p,pos),"empty water container rejected");
    p.setItemInHand(InteractionHand.OFF_HAND,PotionContents.createItemStack(Items.POTION,Potions.WATER));
    check(FieldPreparation.start(p,pos),"fabric preparation start");p.tickCount+=80;FieldPreparation.tick(p);
    check(p.getMainHandItem().is(ModItems.STERILE_FABRIC.get())&&p.getOffhandItem().is(Items.GLASS_BOTTLE),"actual sterilization");
   }
  }finally{FieldPreparation.cancel(p);p.tickCount=tick;p.setSprinting(sprint);p.setItemInHand(InteractionHand.MAIN_HAND,main);p.setItemInHand(InteractionHand.OFF_HAND,off);l.setBlockAndUpdate(pos,original);body.reset();BodyStates.flush(p);}
 }
}
