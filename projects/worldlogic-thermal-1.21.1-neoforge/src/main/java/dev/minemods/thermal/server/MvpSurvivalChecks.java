package dev.minemods.thermal.server;
import dev.minemods.thermal.*;
import dev.minemods.thermal.content.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import java.util.*;
/** Actual recipe/fixture checks plus time-budget trajectories; not a natural spawn expedition. */
final class MvpSurvivalChecks {
 private static void require(boolean value,String detail){if(!value)throw new IllegalStateException("MVP survival: "+detail);}
 private static ItemStack craft(ServerLevel l,Item expected,int count,Item... inputs){
  var grid=CraftingInput.of(2,2,java.util.stream.IntStream.range(0,4).mapToObj(i->i<inputs.length?new ItemStack(inputs[i]):ItemStack.EMPTY).toList());
  var matches=l.getRecipeManager().getRecipesFor(RecipeType.CRAFTING,grid,l);
  require(matches.size()==1,"unique personal-grid recipe "+expected);
  var output=matches.getFirst().value().assemble(grid,l.registryAccess());
  require(output.is(expected)&&output.getCount()==count,"actual output "+expected);return output;
 }
 private static ThermalModel.State advance(ThermalModel.State state,ThermalModel.Exposure exposure,int seconds){
  for(int i=0;i<seconds;i++)state=ThermalModel.tick(state,exposure,1);return state;
 }
 private static ThermalModel.Exposure exp(double air,double heat,double wind,double wet,double ins,double activity,double cool,double vent,double room){
  return new ThermalModel.Exposure(air,heat,wind,wet,ins,activity,false,air,0,cool,vent,0,0,1,1,room);
 }
 static void verify(ServerLevel l,ServerPlayer p){
  var raw=ThermalContent.RAW_FIBER.get();var dry=ThermalContent.FIBER.get();
  var cape=craft(l,ThermalContent.STRAW_CAPE.get(),1,raw,raw,raw,raw);
  var hat=craft(l,ThermalContent.SUN_HAT.get(),1,raw,raw,raw);
  var fan=craft(l,ThermalContent.HAND_FAN.get(),1,raw,raw);
  craft(l,ThermalContent.GRASS_BOOTS.get(),1,raw,raw,dry,dry);
  craft(l,ThermalContent.LEAF_CANOPY_ITEM.get(),2,raw,raw,raw,Items.STICK);
  craft(l,ThermalContent.HEARTH_ITEM.get(),1,Items.COBBLESTONE,Items.COBBLESTONE,Items.COBBLESTONE,Items.COBBLESTONE);
  var coldProfile=((ClimateGarment)cape.getItem()).profile();var hotProfile=((ClimateGarment)hat.getItem()).profile();
  require(hotProfile.sunShield()>=.6&&hotProfile.ventilation()>=.4,"early hat actually protects from sun");
  require(coldProfile.insulation()>=.14&&coldProfile.windShield()>=.15,"early cape has meaningful protection");
  require(((ThermalPackItem)fan.getItem()).charge(fan,-1,ThermalPackItem.clock(l)),"early fan actually charges");
  var origin=new BlockPos(8,108,8);
  Map<BlockPos,BlockState> old=new HashMap<>();
  try{
   for(BlockPos b:BlockPos.betweenClosed(origin.offset(-2,-1,-2),origin.offset(2,3,3))){
    BlockPos q=b.immutable();old.put(q,l.getBlockState(q));l.setBlock(q,Blocks.AIR.defaultBlockState(),2);
   }
   require(EnvironmentSampler.windbreakFactor(l,origin)==1,"open ground has no shelter bonus");
   for(var d:List.of(net.minecraft.core.Direction.NORTH,net.minecraft.core.Direction.WEST)){
    l.setBlock(origin.relative(d),Blocks.STONE.defaultBlockState(),2);
    l.setBlock(origin.relative(d).above(),Blocks.STONE.defaultBlockState(),2);
   }
   require(EnvironmentSampler.windbreakFactor(l,origin)==.65,"two actual walls shield wind without a roof");
   l.setBlock(origin.above(2),ThermalContent.LEAF_CANOPY.get().defaultBlockState(),2);
   require(VentBlock.leafCover(l,origin)&&VentBlock.shades(l,origin),"actual canopy gives shade and rain cover");
   require(!RoomHeat.sampleAt(l,origin,35,25,1,l.getGameTime()).indoor(),"open corner with canopy is not sealed room");
   l.setBlock(origin.above(2),Blocks.AIR.defaultBlockState(),2);
   var hearth=ThermalContent.HEARTH.get();BlockPos at=origin.east(2);
   l.setBlock(at,hearth.defaultBlockState(),3);
   var fuel=new ItemStack(raw,2);var sticks=new ItemStack(Items.STICK,2);
   require(!hearth.ignitePrimitive(l,at,l.getBlockState(at),p,new ItemStack(raw),sticks)&&sticks.getCount()==2,"insufficient tinder consumes nothing");
   require(hearth.ignitePrimitive(l,at,l.getBlockState(at),p,fuel,sticks)&&fuel.isEmpty()&&sticks.getCount()==1,"primitive fire consumes exact natural fuel");
   require(EnvironmentSampler.output(l.getBlockState(at))>0,"real primitive hearth produces radiant heat");
   require(!hearth.ignitePrimitive(l,at,l.getBlockState(at),p,new ItemStack(raw,2),sticks)&&sticks.getCount()==1,"active hearth cannot consume another batch");
   require(FixtureBlock.PRIMITIVE_TICKS<hearth.duration(),"primitive fuel expires sooner than coal");
   l.setBlock(at,Blocks.AIR.defaultBlockState(),3);
   // Tool-free thick snow returns the exact number of layer snowballs, not a duplicated block.
   BlockPos snow=origin.south(2);
   l.setBlock(snow.below(),Blocks.STONE.defaultBlockState(),2);
   l.setBlock(snow,Blocks.SNOW.defaultBlockState().setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS,4),2);
   var box=new net.minecraft.world.phys.AABB(snow).inflate(1);
   var before=l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,box);
   require(SnowGathering.gather(l,snow,p)&&l.getBlockState(snow).isAir(),"four snow layers harvested with empty hand");
   var dropped=l.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,box).stream().filter(e->!before.contains(e)&&e.getItem().is(Items.SNOWBALL)).toList();
   require(dropped.stream().mapToInt(e->e.getItem().getCount()).sum()==4,"four layers produce four snowballs");
   dropped.forEach(e->e.discard());
   require(!SnowGathering.gather(l,snow,p),"snow cannot be harvested twice");
   // Smallest practical four-cell cavity: 1x2x2; sixteen face blocks.
   for(BlockPos b:BlockPos.betweenClosed(origin.offset(-1,-1,-1),origin.offset(1,2,2))){
    BlockPos q=b.immutable();int x=q.getX()-origin.getX(),y=q.getY()-origin.getY(),z=q.getZ()-origin.getZ();
    int edge=(x!=0?1:0)+(y<0||y>1?1:0)+(z<0||z>1?1:0);
    l.setBlock(q,edge==1?Blocks.SNOW_BLOCK.defaultBlockState():Blocks.AIR.defaultBlockState(),2);
   }
   RoomHeat.invalidate(l);RoomHeat.forget(l,origin,l.getGameTime());
   var room=RoomHeat.sampleAt(l,origin,-25,60,.8,l.getGameTime());
   require(room.indoor()&&room.volume()==4,"sixteen-block snow shelter is a real four-cell room");
   // 45 s exposed then 120 s indoors; conservative model benchmark, not a speedrun.
   var cold=advance(ThermalModel.initial(),exp(-25,0,1,0,0,0,0,0,0),45);
   var body=cold;var air=RoomPhysics.initial(-25,60);
   for(int i=0;i<120;i++){
    air=RoomPhysics.step(air,new RoomPhysics.Inputs(-25,60,.035,.22,.35,4,RoomPhysics.occupantHeat(1,4,1),0,0),1);
    body=ThermalModel.tick(body,exp(-25,0,.06,0,0,0,.6,0,air.air()+25),1);
   }
   var exposed=advance(cold,exp(-25,0,1,0,0,0,0,0,0),120);
   require(body.bodyC()>35&&body.bodyC()>exposed.bodyC()+1,"cold benchmark: prompt shelter prevents critical hypothermia during first 165 s");
   var sun=advance(ThermalModel.initial(),exp(42,0,.1,0,0,1,0,0,0),120);
   var protectedHeat=advance(ThermalModel.initial(),exp(42,0,.1,0,.02,0,5,hotProfile.ventilation(),0),120);
   require(protectedHeat.bodyC()<39.5&&protectedHeat.bodyC()<sun.bodyC()-.5,"desert benchmark: rest, shade/fan and hat reduce heat before critical stage");
   require(ClimateModel.skinWetness(0,false,true,0)>ClimateModel.skinWetness(0,false,false,0),"rain protection prevents accumulating wetness");
  }finally{old.forEach((q,s)->l.setBlock(q,s,2));RoomHeat.invalidate(l);EnvironmentSampler.invalidateLocal(l);}
 }
}
