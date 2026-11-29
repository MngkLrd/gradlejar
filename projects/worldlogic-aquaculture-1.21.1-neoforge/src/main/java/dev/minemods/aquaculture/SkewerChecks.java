package dev.minemods.aquaculture;
import dev.minemods.aquaculture.api.AquaApi;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import java.util.*;
final class SkewerChecks{
 private static void require(boolean good,String msg){if(!good)throw new IllegalStateException("Skewer: "+msg);}
 static void run(ServerLevel l){
  for(Species s:Species.ALL){
   ItemStack raw=WholeFishCooking.example(s), cooked=WholeFishCooking.cook(raw,s);
   int g=AquaApi.foodPortion(cooked).orElseThrow().edibleMassGrams();
   require(g==Math.max(1,FishPortions.edibleGrams(raw,s)*4/5)&&raw.getCount()==1,"whole mass "+s.id());
   require(FishPortions.split(cooked,s).stream().mapToInt(p->AquaApi.foodPortion(p).orElseThrow().edibleMassGrams()*p.getCount()).sum()==g,"cooked split "+s.id());
   for(var type:List.of(RecipeType.SMELTING,RecipeType.SMOKING,RecipeType.CAMPFIRE_COOKING)){
    ItemStack result=cook(l,type,new SingleRecipeInput(raw));
    require(ItemStack.isSameItemSameComponents(cooked,result),"whole recipe "+s.id()+" "+type);
   }
  }
  var spear=new ItemStack(Aquaculture.STONE_SPEAR.get());
  for(String id:List.of("perch","pike","trout")){ItemStack raw=WholeFishCooking.example(Species.BY_ID.get(id));require(SpearSkewer.load(spear,raw)&&raw.isEmpty(),"load "+id);}
  var fourth=WholeFishCooking.example(Species.BY_ID.get("carp"));require(!SpearSkewer.load(spear,fourth)&&fourth.getCount()==1,"capacity");
  for(int t=1;t<300;t++)require(!SpearSkewer.heatTick(spear,t),"early cook");
  require(SpearSkewer.contents(spear).stream().allMatch(s->WholeFishCooking.rawSpecies(s)!=null),"still raw");
  require(SpearSkewer.heatTick(spear,300),"300 ticks");
  var reloaded=ItemStack.parseOptional(l.registryAccess(),spear.save(l.registryAccess()));
  require(SpearSkewer.contents(reloaded).size()==3,"persistent load");
  for(int i=0;i<3;i++)require(AquaApi.foodPortion(SpearSkewer.unload(reloaded)).orElseThrow().preparation()==AquaApi.Preparation.COOKED,"unload cooked");
  require(SpearSkewer.unload(reloaded).isEmpty(),"empty no duplicate");
 }
 private static <T extends AbstractCookingRecipe> ItemStack cook(ServerLevel l,RecipeType<T> type,SingleRecipeInput in){return l.getRecipeManager().getRecipeFor(type,in,l).orElseThrow().value().assemble(in,l.registryAccess());}
}
