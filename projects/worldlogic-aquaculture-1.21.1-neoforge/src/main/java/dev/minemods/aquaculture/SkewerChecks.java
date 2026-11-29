package dev.minemods.aquaculture;
import dev.minemods.aquaculture.api.AquaApi;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import java.util.*;
final class SkewerChecks{
 private static void require(boolean good,String msg){if(!good)throw new IllegalStateException("Skewer: "+msg);}
 static void run(ServerLevel l){
  AquaSpearMotion.verify();
  for(Species s:Species.ALL){
   require(SkewerChecks.class.getResource("/assets/aquaculture/textures/entity/fish/cooked/"+s.id()+".png")!=null,"generated cooked 3D texture "+s.id());
   try(var model=SkewerChecks.class.getResourceAsStream("/assets/aquaculture/models/item/cooked_"+s.id()+".json")){
    require(model!=null,"cooked whole item model "+s.id());
    var json=com.google.gson.JsonParser.parseString(new String(model.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
    require(json.get("parent").getAsString().equals("builtin/entity"),"cooked whole 3D item renderer parent "+s.id());
   }catch(Exception e){throw new IllegalStateException("cooked item model "+s.id(),e);}
   require(SkewerChecks.class.getResource("/assets/aquaculture/models/item/raw_"+s.id()+".json")!=null,"raw whole item model "+s.id());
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
  heldHeat(l);
  lodged(l);
  animalDamage(l);
 }
 private static void heldHeat(ServerLevel l){
  var player=net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(l);
  var hand=net.minecraft.world.InteractionHand.OFF_HAND;var main=net.minecraft.world.InteractionHand.MAIN_HAND;
  var prevMain=player.getMainHandItem().copy();var prevOff=player.getOffhandItem().copy();var pos=player.position();float yaw=player.getYRot(),pitch=player.getXRot();
  var p=new net.minecraft.core.BlockPos(8,117,8);Map<net.minecraft.core.BlockPos,net.minecraft.world.level.block.state.BlockState> saved=new LinkedHashMap<>();
  try{
   for(int x=-1;x<=1;x++)for(int z=-1;z<=3;z++)for(int y=0;y<=3;y++){var q=p.offset(x,y,z);saved.put(q,l.getBlockState(q));l.setBlock(q,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2|16);}
   player.setPos(p.getX()+.5,p.getY(),p.getZ()+.5);player.setYRot(0);player.setXRot(35);
   var spear=new ItemStack(Aquaculture.STONE_SPEAR.get());var fish=WholeFishCooking.example(Species.BY_ID.get("perch"));
   player.setItemInHand(hand,spear);player.setItemInHand(main,fish);
   fish.getItem().use(l,player,main);require(player.getMainHandItem().isEmpty()&&SpearSkewer.contents(spear).size()==1,"actual main/offhand loading");
   require(!SpearSkewer.heat(l,player),"air not heat");
   var fire=p.south(2);var camp=net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState();
   l.setBlock(fire,camp.setValue(net.minecraft.world.level.block.CampfireBlock.LIT,true),2|16);
   require(SpearSkewer.heat(l,player),"aimed lit campfire");
   require(SpearSkewer.progress(spear)==0,"no passive roasting");
   spear.getItem().use(l,player,hand);require(player.isUsingItem(),"right click begins roast");
   ((StoneSpear)spear.getItem()).onUseTick(l,player,spear,71999);
   var tag=spear.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
   require(tag.getInt("wl_roast_ticks")==1,"actual offhand item tick");
   l.setBlock(fire,camp.setValue(net.minecraft.world.level.block.CampfireBlock.LIT,false),2|16);require(!SpearSkewer.heat(l,player),"unlit campfire");
   ((StoneSpear)spear.getItem()).onUseTick(l,player,spear,71998);require(SpearSkewer.progress(spear)==0,"loss of heat clears progress");
   l.setBlock(fire,camp.setValue(net.minecraft.world.level.block.CampfireBlock.LIT,true),2|16);
   l.setBlock(p.south().above(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2|16);require(!SpearSkewer.heat(l,player),"solid obstruction");
   l.setBlock(p.south().above(),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),2|16);
   for(int t=1;t<=300;t++)SpearSkewer.heatTick(spear,l.getGameTime()+t);
   require(AquaApi.foodPortion(SpearSkewer.contents(spear).getFirst()).isPresent(),"heated whole fish");
   ((StoneSpear)spear.getItem()).releaseUsing(spear,l,player,71700);player.stopUsingItem();
   player.setYRot(180);
   spear.getItem().use(l,player,hand);
   require(SpearSkewer.contents(spear).isEmpty(),"actual offhand unload");
   require(player.getMainHandItem().is(Aquaculture.COOKED_WHOLE.get("perch").get()),"cooked whole fish placed in receiving hand");
   require(AquaApi.foodPortion(player.getMainHandItem()).orElseThrow().preparation()==AquaApi.Preparation.COOKED,"removed fish is edible cooked whole");
   player.setItemInHand(main,ItemStack.EMPTY);
  }finally{player.stopUsingItem();player.setItemInHand(main,prevMain);player.setItemInHand(hand,prevOff);player.setPos(pos.x,pos.y,pos.z);player.setYRot(yaw);player.setXRot(pitch);saved.forEach((q,b)->l.setBlock(q,b,2|16));}
 }
 private static void animalDamage(ServerLevel l){
  var cow=net.minecraft.world.entity.EntityType.COW.create(l);
  var spear=Aquaculture.SPEAR_PROJECTILE.get().create(l);
  try{
   cow.setPos(8.5,119,8.5);require(l.addFreshEntity(cow),"cow fixture");
   float hp=cow.getHealth();
   spear.setPos(8.5,119,7.5);spear.onHitEntity(new net.minecraft.world.phys.EntityHitResult(cow));
   require(cow.getHealth()<hp,"spear damages ordinary living animal");
  }finally{cow.discard();spear.discard();}
 }
 private static void lodged(ServerLevel l){
  var p=new net.minecraft.core.BlockPos(8,117,8);var saved=l.getBlockState(p);
  var e=Aquaculture.SPEAR_PROJECTILE.get().create(l);
  var player=net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(l);
  ItemStack item=new ItemStack(Aquaculture.STONE_SPEAR.get());item.setDamageValue(7);
  try{
   l.setBlock(p,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2|16);
   e.setItem(item);e.setRecoverable(true);e.setOwner(player);e.setPos(p.getX()+.5,p.getY()+2,p.getZ()+.5);e.setDeltaMovement(0,-1,0);
   e.setDeltaMovement(0,-1.5,0);e.tick();
   require(e.lodged()&&e.isPickable()&&e.getDeltaMovement().lengthSqr()==0,"embedded projectile");
   var pos=e.position();for(int i=0;i<5;i++)e.tick();require(!e.isRemoved()&&e.position().distanceToSqr(pos)<1e-8,"persistent embedded position");
   require(e.getY()>p.getY()+1.9&&e.getPickRadius()>=.4f,"clickable shaft rather than buried point");
   var nbt=e.saveWithoutId(new net.minecraft.nbt.CompoundTag());var restored=Aquaculture.SPEAR_PROJECTILE.get().create(l);
   try{restored.load(nbt);require(restored.lodged()&&restored.position().distanceToSqr(pos)<1e-8&&restored.getItem().getDamageValue()==7,"embedded save roundtrip");}finally{restored.discard();}
   int slot=player.getInventory().getFreeSlot();require(slot>=0,"pickup fixture inventory");
   e.interact(player,net.minecraft.world.InteractionHand.MAIN_HAND);
   require(e.isRemoved()&&player.getInventory().getItem(slot).is(Aquaculture.STONE_SPEAR.get())&&player.getInventory().getItem(slot).getDamageValue()==7,"same spear recovered");
   player.getInventory().setItem(slot,ItemStack.EMPTY);
  }finally{if(e!=null)e.discard();l.setBlock(p,saved,2|16);}
 }
 private static <T extends AbstractCookingRecipe> ItemStack cook(ServerLevel l,RecipeType<T> type,SingleRecipeInput in){return l.getRecipeManager().getRecipeFor(type,in,l).orElseThrow().value().assemble(in,l.registryAccess());}
}
