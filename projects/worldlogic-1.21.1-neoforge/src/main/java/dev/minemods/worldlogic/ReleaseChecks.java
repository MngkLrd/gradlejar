package dev.minemods.worldlogic;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
public final class ReleaseChecks {
 private static void check(boolean ok,String detail){if(!ok)throw new IllegalStateException("World Logic test failed: "+detail);}
 public static void run(){
  AnimationChecks.verify();
  TabLayout.verify();
  PhysicalMaterialChecks.verify();
  TreeDescent.verify();
  RiverCurrent.verify();GroundMotion.verify();NaturalDarkness.verify();
  check(Rules.keys().size()>=115,"rule count");
  check(EnvironmentPhysics.crampedFactor(2,true)<EnvironmentPhysics.crampedFactor(2,false),"cramped mining geometry");
  check(EnvironmentPhysics.swingFactor(2)<EnvironmentPhysics.swingFactor(0),"weapon clearance");
  check(EnvironmentPhysics.currentStrength(4,1)<EnvironmentPhysics.currentStrength(1,1),"current mass");
  check(StructuralHazards.minBurn(2)<StructuralHazards.minBurn(1),"burn exposure");
  check(StructuralHazards.quenched(Blocks.STONE_BRICKS.defaultBlockState()).is(Blocks.CRACKED_STONE_BRICKS),"quench reaction");
  check(Trauma.guardRisk(10,3,90)>Trauma.guardRisk(4,1,0),"guard overload curve");
  check(Trauma.aggravation(100)>Trauma.aggravation(0),"injury aggravation curve");
  check(Trauma.armFactor(true)<Trauma.armFactor(false),"arm injury mining penalty");
  check(ImpactDynamics.hitRisk(10,3,80,true)>ImpactDynamics.hitRisk(2,1,0,false),"knockdown risk");
  check(ImpactDynamics.collisionRisk(.4,3)>ImpactDynamics.collisionRisk(.1,1),"collision momentum");
  check(ImpactDynamics.shockRadius(10,40)<=5,"shockwave bound");
  check(GroundHazards.recoveryExtra(100,4,8)>GroundHazards.recoveryExtra(0,0,0),"ground recovery curve");
  check(GroundHazards.landingRisk(6,4,true,80)>GroundHazards.landingRisk(3,0,false,0),"heavy landing curve");
  check(Balance.threshold(true,80,2)<Balance.threshold(false,0,0),"injury lowers balance threshold");
  check(Balance.slipRisk(true,80,2,.1)>Balance.slipRisk(false,0,0,0),"injured slip risk");
  check(Balance.duration(1,true)>Balance.duration(.5,false),"fall recovery time");
  check(Condition.weakness(.2,5)>Condition.weakness(1,20),"condition curve");
  check(TravelPhysics.boatFactor(7)<TravelPhysics.boatFactor(1),"boat overload curve");
  check(TravelPhysics.crashDamage(.2)==0&&TravelPhysics.crashDamage(.8)>0,"wall impact threshold");
  check(TorchLifetime.lifetime(2)<TorchLifetime.lifetime(1),"torch lifetime scaling");
  check(Expedition.armorLoad(new ItemStack(Items.IRON_CHESTPLATE))>Expedition.armorLoad(new ItemStack(Items.LEATHER_CHESTPLATE)),"armor diving tradeoff");
  check(CombatConsequences.healDelay(10,1)>CombatConsequences.healDelay(2,1),"damage recovery curve");
  check(CombatConsequences.cargoLoss(4,1)==0&&CombatConsequences.cargoLoss(20,2)==3,"bounded cargo breakage");
  check(CombatConsequences.armorWork(4)>CombatConsequences.armorWork(0),"armor exertion curve");
  check(Expedition.shieldFraction(100)<Expedition.shieldFraction(0),"shield fatigue");
  check(Expedition.restRecovery(true)>Expedition.restRecovery(false),"shelter rest");
  check(Rules.addonSummary().contains("hydration=")&&Rules.addonSummary().contains("worldlogicterrain="),"all five addon ownership records");
  var baseline=Rules.preset("superrealism");
  check("superrealism".equals(baseline.get("preset")),"single Superrealism profile");
  for(String key:Rules.keys())check(Boolean.parseBoolean(baseline.get(key)),"Superrealism default "+key);
  check(Rules.on("modeled_weather")&&!Rules.on("downhill_falls")&&!Rules.keys().contains("downhill_falls")&&!Rules.on("unstable_footing")&&!Rules.keys().contains("unstable_footing")&&!Rules.on("desperate_climb")&&!Rules.keys().contains("desperate_climb")&&!Rules.on("rolling_descent")&&!Rules.keys().contains("rolling_descent"),"weather enabled; cliff, climb-slip and prone roll-down retired");
  check(Boolean.parseBoolean(baseline.get("failed_jump_falls")),"failed jump stumble enabled by default");
  check(Balance.jumpCollisionEligible(true,.06,0,.06)&&!Balance.jumpCollisionEligible(false,.06,0,.06)&&!Balance.jumpCollisionEligible(true,0,0,0),"jump motion gating");
  check(Balance.jumpCollisionEligible(true,.02,0,.04,true)&&!Balance.jumpCollisionEligible(true,0,0,0,true),"actual horizontal contact catches short blocked jumps");
  check(Balance.failedJumpCollision(true,true,false,.02,.03,.04,true)&&!Balance.failedJumpCollision(true,true,true,.02,.03,.04,true)&&!Balance.failedJumpCollision(false,true,false,.2,.2,.2,true),"blocked jump collision, step-up and grounded controls");
  check(Balance.failedJumpLanding(true,false,true,false,110,100,0,64,64,false),"failed jump stumble on blocked landing");
  check(!Balance.failedJumpLanding(false,false,true,false,110,100,0,64,64,false),"failed jump toggle respected");
  check(!Balance.failedJumpLanding(true,false,true,true,110,100,0,64,64,false),"normal ground step excluded");
  check(!Balance.failedJumpLanding(true,false,true,false,110,100,0,65,64,false),"successful raised landing excluded");
  check(!Balance.failedJumpLanding(true,false,true,false,110,100,101,64,64,false),"recent fall cooldown respected");
  check(!Balance.failedJumpLanding(true,false,true,false,110,100,0,64,64,true),"sneaking excluded");
  var savedRules=Rules.snapshot();
  try{
   Rules.apply(baseline);
   check(!Balance.fallReasonEnabled("slope")&&!Balance.fallReasonEnabled("edge")&&Balance.fallReasonEnabled("jump"),"slope/edge knockdowns disabled; failed jump stumbling enabled");
   check(Rules.on("physical_falls")&&Rules.on("heavy_landing")&&Balance.fallReasonEnabled("landing")&&Balance.fallReasonEnabled("collision"),"unrelated fall and impact mechanics retained");
   var diagnostic=new java.util.LinkedHashMap<>(baseline);diagnostic.put("downhill_falls","true");diagnostic.put("unstable_footing","true");diagnostic.put("desperate_climb","true");diagnostic.put("rolling_descent","true");diagnostic.put("failed_jump_falls","false");Rules.apply(diagnostic);
   check(!Balance.fallReasonEnabled("slope")&&!Balance.fallReasonEnabled("edge")&&!Rules.on("downhill_falls")&&!Rules.on("unstable_footing")&&!Rules.on("desperate_climb")&&!Rules.on("rolling_descent")&&!Balance.fallReasonEnabled("jump"),"cliff slip systems remain hard-disabled; jump diagnostic override is isolated");
  }finally{Rules.apply(savedRules);}
  for(String family:Rules.tuningKeys())check(Double.parseDouble(baseline.get("strength."+family))==1,"realism intensity "+family);
  for(String retired:new String[]{"light","normal","realistic","hardcore","custom"}){
   boolean rejected=false;try{Rules.preset(retired);}catch(IllegalArgumentException ex){rejected=true;}
   check(rejected,"retired profile "+retired);
  }
  var i=new Impulse(new Vec3(1,0,2),2);check(Math.abs(i.energy()-5)<.0001,"impact energy");
  var r=i.reflect(new Vec3(1,0,0),.5);check(Math.abs(r.x+.5)<.0001&&Math.abs(r.z-1)<.0001,"reflection");
  check(Material.weight(new ItemStack(Items.IRON_BLOCK))>Material.weight(new ItemStack(Items.FEATHER)),"item weights");
  check(Content.TORCH.get().defaultBlockState().getLightEmission()==0,"extinguished torch");
  check(new FurnaceBlockEntity(BlockPos.ZERO,Blocks.FURNACE.defaultBlockState()) instanceof FurnaceHeatAccess,"furnace mixin loaded");
 }
 public static void started(ServerStartedEvent e){
  if(!Boolean.getBoolean("worldlogic.ci"))return;
  run();var l=e.getServer().overworld();
  TerrainChecks.verify(l);
  ApiChecks.verify(l);
  verifyWorld(l);
 }
 public static void verifyWorld(net.minecraft.server.level.ServerLevel l){
  AnimationChecks.verifyWorld(l);
  PolarClimateAudit.verify(l);
  PhysicalMaterialChecks.verifyLoaded(l);
  ExcavationChecks.verify(l);
  HealChecks.verify(l);
  HerdChecks.verify(l);
  HostileSpawnPolicy.verify(l);
  ExertionModifiers.verify(net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(l));
  CoreCreativeTab.verify(l);
  GuideCatalog.verify(l);
  check(Material.block(Blocks.GLASS.defaultBlockState(),"glass"),"glass tag");
  check(Material.block(Blocks.IRON_BLOCK.defaultBlockState(),"ricochet_metal"),"metal tag");
  check(Material.item(new ItemStack(Items.GLASS_BOTTLE),"fragile_cargo"),"fragile cargo tag");
  check(TorchLifeData.get(l)!=null,"torch persistence");
  check(Material.item(new ItemStack(Items.IRON_AXE),"heavy_weapons"),"heavy weapon tag");
  check(Material.block(Blocks.ROOTED_DIRT.defaultBlockState(),"rough_terrain"),"rough terrain tag");
  check(Material.item(new ItemStack(Items.IRON_SWORD),"disarmable"),"disarm tag");
  check(Material.block(Blocks.CLAY.defaultBlockState(),"structural_weak"),"weak structure tag");
  check(StructuralHazards.verifyWorld(l),"live world support and falling debris fixture");
  check(Material.block(Blocks.PACKED_ICE.defaultBlockState(),"ice_ceiling"),"ice tag");
  check(WorldState.get(l)!=null&&PocketData.get(l)!=null,"saved data");
  org.slf4j.LoggerFactory.getLogger("WorldLogic").info("WORLDLOGIC_CORE_TESTS_PASSED");
 }
}
