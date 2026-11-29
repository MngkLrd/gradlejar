package dev.minemods.worldlogic;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
/** Live entity fixtures, no permanent spawned animals. */
final class HerdChecks {
 private static void require(boolean v,String s){if(!v)throw new IllegalStateException("herd: "+s);}
 static void verify(ServerLevel l){
  var a=EntityType.COW.create(l);var b=EntityType.COW.create(l);var c=EntityType.COW.create(l);var sheep=EntityType.SHEEP.create(l);
  require(a!=null&&b!=null&&c!=null&&sheep!=null,"real animal creation");
  var origin=l.getSharedSpawnPos();double x=origin.getX(),y=origin.getY()+2,z=origin.getZ();
  a.setUUID(new UUID(0,20));b.setUUID(new UUID(0,10));c.setUUID(new UUID(0,1));sheep.setUUID(new UUID(0,0));
  a.setPos(x,y,z);b.setPos(x+9,y,z);c.setPos(x+40,y,z);sheep.setPos(x+8,y,z);
  require(WildHerds.profile(EntityType.WOLF)!=null&&WildHerds.profile(EntityType.COD)==null,"wolf pack cohesion and Aqua ownership");
  require(WildHerds.leader(a,List.of(c,sheep,b))==b,"stable local same-species leader");
  require(WildHerds.follow(a,b),"separated follower");
  b.setPos(x+2,y,z);require(!WildHerds.follow(a,b),"spacing prevents crowding");
  b.setPos(x+9,y,z);WildHerds.markManaged(b);require(WildHerds.leader(a,List.of(b))==a&&!WildHerds.follow(a,b),"managed animal exclusion");
  b.getPersistentData().remove("worldlogic_herd_managed");b.setAge(-24000);require(!WildHerds.follow(a,b),"baby retains parent goal");b.setAge(0);
  Ecology.panic(b,l.getGameTime()+100);require(!WildHerds.follow(a,b),"panic overrides cohesion");
  var goal=new WildHerds.HerdGoal(a);require(goal.getFlags().contains(net.minecraft.world.entity.ai.goal.Goal.Flag.MOVE),"single movement owner");
  var biomes=l.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
  for(String id:List.of("dry_savanna","humid_savanna","prairie","tallgrass_prairie","temperate_steppe","subtropical_grassland")){
   var biome=biomes.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("worldlogic",id));
   require(biome!=null&&biome.getMobSettings().getCreatureProbability()>=.15f,"actual creature probability "+id);
   require(biome.getMobSettings().getMobs(net.minecraft.world.entity.MobCategory.CREATURE).unwrap().stream().anyMatch(s->s.type==EntityType.COW&&s.maxCount>=6&&s.minCount>=3),"actual cattle group configuration "+id);
  }
  FaunaChecks.verify(l,a,b);
  org.slf4j.LoggerFactory.getLogger("WorldLogic").info("WORLDLOGIC_HERD_CHECKS_PASSED");
 }
}
