package dev.minemods.aquaculture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import java.util.*;
final class FishingChecks{
 private static void require(boolean good,String msg){if(!good)throw new IllegalStateException("Fishing: "+msg);}
 static void run(ServerLevel l){
  var rec=l.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"stone_spear")).orElseThrow().value();
  require(rec instanceof CraftingRecipe,"spear recipe");
  var grid=CraftingInput.of(3,3,List.of(ItemStack.EMPTY,ItemStack.EMPTY,new ItemStack(Items.COBBLESTONE),ItemStack.EMPTY,new ItemStack(Items.STICK),ItemStack.EMPTY,new ItemStack(Items.STICK),ItemStack.EMPTY,ItemStack.EMPTY));
  var recipe=(CraftingRecipe)rec;require(recipe.matches(grid,l)&&recipe.assemble(grid,l.registryAccess()).is(Aquaculture.STONE_SPEAR.get()),"diagonal craft");
  require(new ItemStack(Aquaculture.STONE_SPEAR.get()).getMaxDamage()==48,"durability");
  var p=new BlockPos(8,110,8);Map<BlockPos,BlockState> saved=new LinkedHashMap<>();
  var player=FakePlayerFactory.getMinecraft(l);var oldPos=player.position();Fish fish=null;ThrownStoneSpear spear=null;
  try{
   for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=-1;y<=1;y++){BlockPos q=p.offset(x,y,z);saved.put(q,l.getBlockState(q));l.setBlock(q,Blocks.WATER.defaultBlockState(),2|16);}
   player.setPos(p.getX()+.5,p.getY()+.1,p.getZ()+.5);
   Species s=Species.BY_ID.get("perch");fish=(Fish)Aquaculture.TYPES.get(s.id()).get().create(l);
   fish.moveTo(p.getX()+.5,p.getY()+.1,p.getZ()+.5,0,0);require(l.addFreshEntity(fish)&&FishWater.contact(fish),"live water specimen");
   Vec3 point=AquaFishing.center(fish);require(AquaFishing.eligible(l,fish,point),"reachable actual catch");
   fish.setEcologyPanic(true);require(!AquaFishing.eligible(l,fish,point),"panicked fish not caught");fish.setEcologyPanic(false);
   spear=Aquaculture.SPEAR_PROJECTILE.get().create(l);require(spear!=null,"spear factory");spear.setOwner(player);spear.setPos(point.x,point.y,point.z);spear.setItem(new ItemStack(Aquaculture.STONE_SPEAR.get()));
   require(spear.getItem().is(Aquaculture.STONE_SPEAR.get()),"projectile item");
   require(AquaFishing.capture(l,fish,player,point)&&fish.isRemoved(),"one actual catch transferred");
   require(!AquaFishing.capture(l,fish,player,point),"no duplicated catch");
   var drops=l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(p).inflate(3),e->e.getItem().is(Aquaculture.RAW.get(s.id()).get()));
   require(drops.size()==1,"one catch item");drops.forEach(net.minecraft.world.entity.Entity::discard);
  }finally{if(fish!=null)fish.discard();if(spear!=null)spear.discard();player.setPos(oldPos.x,oldPos.y,oldPos.z);saved.forEach((q,state)->l.setBlock(q,state,2|16));}
 }
}
