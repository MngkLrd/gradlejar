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
  var reloaded=ItemStack.parse(l.registryAccess(),spear.save(l.registryAccess())).orElseThrow();
  require(SpearSkewer.contents(reloaded).size()==3,"persistent load");
  for(int i=0;i<3;i++)require(AquaApi.foodPortion(SpearSkewer.unload(reloaded)).orElseThrow().preparation()==AquaApi.Preparation.COOKED,"unload cooked");
  require(SpearSkewer.unload(reloaded).isEmpty(),"empty no duplicate");
  ItemStack interrupted=new ItemStack(Aquaculture.STONE_SPEAR.get());require(SpearSkewer.load(interrupted,WholeFishCooking.example(Species.BY_ID.get("perch"))),"interrupted fixture");
  for(int t=1;t<=299;t++)require(!SpearSkewer.heatTick(interrupted,t),"interrupted early");
  require(!SpearSkewer.heatTick(interrupted,305),"interruption resets heat");
  for(int t=306;t<604;t++)require(!SpearSkewer.heatTick(interrupted,t),"fresh interval");
  require(SpearSkewer.heatTick(interrupted,604),"fresh full interval");
  lodged(l);
 }
 private static void lodged(ServerLevel l){
  var p=new net.minecraft.core.BlockPos(8,117,8);var saved=l.getBlockState(p);
  var e=Aquaculture.SPEAR_PROJECTILE.get().create(l);
  var player=net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(l);
  ItemStack item=new ItemStack(Aquaculture.STONE_SPEAR.get());item.setDamageValue(7);
  try{
   l.setBlock(p,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2|16);
   e.setItem(item);e.setRecoverable(true);e.setOwner(player);e.setPos(p.getX()+.5,p.getY()+2,p.getZ()+.5);e.setDeltaMovement(0,-1,0);
   e.onHit(new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(p.getX()+.5,p.getY()+1,p.getZ()+.5),net.minecraft.core.Direction.UP,p,false));
   require(e.lodged()&&e.isPickable()&&e.getDeltaMovement().lengthSqr()==0,"embedded projectile");
   var pos=e.position();for(int i=0;i<5;i++)e.tick();require(!e.isRemoved()&&e.position().distanceToSqr(pos)<1e-8,"persistent embedded position");
   int slot=player.getInventory().getFreeSlot();require(slot>=0,"pickup fixture inventory");
   e.interact(player,net.minecraft.world.InteractionHand.MAIN_HAND);
   require(e.isRemoved()&&player.getInventory().getItem(slot).is(Aquaculture.STONE_SPEAR.get())&&player.getInventory().getItem(slot).getDamageValue()==7,"same spear recovered");
   player.getInventory().setItem(slot,ItemStack.EMPTY);
  }finally{if(e!=null)e.discard();l.setBlock(p,saved,2|16);}
 }
 private static <T extends AbstractCookingRecipe> ItemStack cook(ServerLevel l,RecipeType<T> type,SingleRecipeInput in){return l.getRecipeManager().getRecipeFor(type,in,l).orElseThrow().value().assemble(in,l.registryAccess());}
}
