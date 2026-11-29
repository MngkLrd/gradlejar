package dev.minemods.worldlogic;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import dev.minemods.worldlogic.api.WorldLogicFauna.*;

/** Real food entities and existing safe shelters only. All claims are transient server-thread state. */
public final class FaunaResources{
 private FaunaResources(){}
 private static final Map<ResourceLocation,ScavengingProfile> FOOD=new ConcurrentHashMap<>();
 private static final Map<ResourceLocation,ShelterProfile> SHELTERS=new ConcurrentHashMap<>();
 private record Claim(UUID owner,long until){}
 private static final Map<ItemEntity,Claim> CLAIMS=new WeakHashMap<>();
 private static Profile addon(ResourceLocation id){
  Objects.requireNonNull(id);if(id.getNamespace().equals("minecraft")||id.getNamespace().equals("worldlogic"))throw new IllegalArgumentException("Addon species required");
  return FaunaRuntime.profile(id).orElseThrow(()->new IllegalArgumentException("Register species first"));
 }
 public static void registerScavenging(ResourceLocation species,ScavengingProfile p){
  if(addon(species).diet()==Diet.HERBIVORE)throw new IllegalArgumentException("Herbivore scavenging");
  Objects.requireNonNull(p);var old=FOOD.putIfAbsent(species,p);if(old!=null&&!old.equals(p))throw new IllegalArgumentException("Conflicting scavenging profile");
 }
 public static void registerShelter(ResourceLocation species,ShelterProfile p){
  addon(species);Objects.requireNonNull(p);var old=SHELTERS.putIfAbsent(species,p);if(old!=null&&!old.equals(p))throw new IllegalArgumentException("Conflicting shelter profile");
 }
 static boolean usesActualFood(PathfinderMob m){return FOOD.containsKey(FaunaBehavior.id(m));}
 static ShelterProfile shelter(PathfinderMob m){return SHELTERS.get(FaunaBehavior.id(m));}
 private static boolean sameThread(PathfinderMob m,ItemEntity item){
  return m.level() instanceof ServerLevel l&&l.getServer().isSameThread()&&item.level()==l;
 }
 static boolean available(PathfinderMob m,ItemEntity item){
  if(item==null||!sameThread(m,item)||!item.isAddedToLevel()||!item.isAlive()||item.getItem().isEmpty()||item.hasPickUpDelay())return false;
  var l=(ServerLevel)m.level();if(!l.hasChunkAt(item.blockPosition()))return false;
  var c=CLAIMS.get(item);return c==null||c.until()<=l.getGameTime()||c.owner().equals(m.getUUID());
 }
 static boolean scavengeEligible(PathfinderMob m,ItemEntity item){
  var p=FOOD.get(FaunaBehavior.id(m));
  return p!=null&&p.items().contains(BuiltInRegistries.ITEM.getKey(item.getItem().getItem()));
 }
 public static Optional<FoodSource> source(PathfinderMob m,ItemEntity item){
  if(!available(m,item)||!scavengeEligible(m,item)||!FaunaBehavior.valid(m)||!((ServerLevel)m.level()).getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))return Optional.empty();
  var c=CLAIMS.get(item);return Optional.of(new FoodSource(BuiltInRegistries.ITEM.getKey(item.getItem().getItem()),item.getItem().getCount(),c!=null&&c.until()>m.level().getGameTime()&&c.owner().equals(m.getUUID())));
 }
 static boolean claim(PathfinderMob m,ItemEntity item){
  if(!available(m,item))return false;
  CLAIMS.put(item,new Claim(m.getUUID(),m.level().getGameTime()+100));return true;
 }
 /** The single actual-item transaction. Production AI adds the ecology-validity gate before calling it. */
 static boolean consumeActualFood(PathfinderMob m,ItemEntity item){
  if(!(m.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!l.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)||FaunaRuntime.hunger(m)<35||!FaunaBehavior.edible(m,item)||m.distanceToSqr(item)>2.25||!m.hasLineOfSight(item)||!claim(m,item))return false;
  try{var stack=item.getItem().copy();stack.shrink(1);if(stack.isEmpty())item.discard();else item.setItem(stack);FaunaRuntime.feed(m,30);return true;}finally{release(m,item);}
 }
 static void release(PathfinderMob m,ItemEntity item){
  if(!sameThread(m,item))return;var c=CLAIMS.get(item);if(c!=null&&c.owner().equals(m.getUUID()))CLAIMS.remove(item);
 }
 private static boolean dangerous(BlockState b){
  return b.is(Blocks.FIRE)||b.is(Blocks.SOUL_FIRE)||b.is(Blocks.CAMPFIRE)||b.is(Blocks.SOUL_CAMPFIRE)||b.is(Blocks.CACTUS)||b.is(Blocks.MAGMA_BLOCK)||b.is(Blocks.POWDER_SNOW)||b.is(Blocks.SWEET_BERRY_BUSH);
 }
 private static boolean covered(ServerLevel l,BlockPos pos,net.minecraft.world.phys.AABB box){
  int from=Math.max(pos.getY()+1,(int)Math.floor(box.maxY)+1),to=Math.min(l.getMaxBuildHeight()-1,pos.getY()+12);
  for(int y=from;y<=to;y++){
   var q=new BlockPos(pos.getX(),y,pos.getZ());if(!l.hasChunkAt(q))return false;
   var state=l.getBlockState(q);
   if(state.is(BlockTags.LEAVES)||state.isFaceSturdy(l,q,Direction.DOWN)||state.getLightBlock(l,q)>=8)return true;
  }
  return false;
 }
 public static boolean shelterSite(PathfinderMob m,BlockPos pos){
  var policy=shelter(m);
  if(policy==null||!(m.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||l.isOutsideBuildHeight(pos)||!l.hasChunkAt(pos)||pos.distSqr(m.blockPosition())>policy.searchRadius()*policy.searchRadius())return false;
  Vec3 v=Vec3.atBottomCenterOf(pos);var box=m.getBoundingBox().move(v.x-m.getX(),v.y-m.getY(),v.z-m.getZ()).deflate(.001);
  if(!covered(l,pos,box))return false;
  var min=BlockPos.containing(box.minX,box.minY-1,box.minZ);var max=BlockPos.containing(box.maxX,box.maxY,box.maxZ);
  for(var q:BlockPos.betweenClosed(min,max)){
   if(l.isOutsideBuildHeight(q)||!l.hasChunkAt(q)||!l.getFluidState(q).isEmpty()||dangerous(l.getBlockState(q)))return false;
   if(q.getY()==min.getY()&&!l.getBlockState(q).isFaceSturdy(l,q,Direction.UP))return false;
  }
  return l.noCollision(m,box);
 }
 static boolean reachableShelter(PathfinderMob m,BlockPos pos){
  if(!shelterSite(m,pos))return false;
  var l=(ServerLevel)m.level();var from=m.blockPosition();int minX=Math.min(from.getX(),pos.getX())>>4,maxX=Math.max(from.getX(),pos.getX())>>4,minZ=Math.min(from.getZ(),pos.getZ())>>4,maxZ=Math.max(from.getZ(),pos.getZ())>>4;
  for(int x=minX-1;x<=maxX+1;x++)for(int z=minZ-1;z<=maxZ+1;z++)if(l.getChunkSource().getChunkNow(x,z)==null)return false;
  var path=m.getNavigation().createPath(pos,0);if(path==null||!path.canReach())return false;
  for(int i=0;i<path.getNodeCount();i++){var n=path.getNode(i);if(!l.hasChunkAt(new BlockPos(n.x,n.y,n.z)))return false;}
  return true;
 }
 static void verify(ServerLevel l){
  var a=EntityType.WOLF.create(l);var b=EntityType.WOLF.create(l);if(a==null||b==null)throw new IllegalStateException("scavenger fixture");
  var key=FaunaBehavior.id(a);var old=FOOD.put(key,new ScavengingProfile(Set.of(BuiltInRegistries.ITEM.getKey(Items.BEEF))));
  var policy=SHELTERS.put(key,new ShelterProfile(8));
  var pos=new BlockPos(12,250,12);var saved=new LinkedHashMap<BlockPos,BlockState>();var worldState=WorldState.get(l);long floorKey=pos.below().asLong();boolean floorWasPlaced=worldState.placed.contains(floorKey);ItemEntity food=null;ItemEntity wrong=null;
  try{
   for(int x=10;x<=14;x++)for(int z=10;z<=14;z++)for(int y=249;y<=253;y++){var q=new BlockPos(x,y,z);saved.put(q,l.getBlockState(q));l.setBlock(q,(y==249||y==252?Blocks.STONE:Blocks.AIR).defaultBlockState(),2|16);}
   a.moveTo(12.5,250,12.5,0,0);b.moveTo(13.5,250,12.5,0,0);a.setOnGround(true);b.setOnGround(true);
   if(!l.addFreshEntity(a)||!l.addFreshEntity(b))throw new IllegalStateException("scavenger live animal insertion");
   a.getPersistentData().putInt("worldlogic_hunger",80);b.getPersistentData().putInt("worldlogic_hunger",80);
   food=new ItemEntity(l,12.5,250.25,12.8,new ItemStack(Items.BEEF,1));wrong=new ItemEntity(l,4.5,111.25,4.8,new ItemStack(Items.STICK,1));
   food.setPickUpDelay(0);wrong.setPickUpDelay(0);
   if(!l.addFreshEntity(food)||!l.addFreshEntity(wrong))throw new IllegalStateException("scavenger item insertion");
   if(!usesActualFood(a)||!scavengeEligible(a,food)||scavengeEligible(a,wrong)||!claim(a,food)||available(b,food))throw new IllegalStateException("scavenger eligible item and exclusive claim");
   release(b,food);if(available(b,food))throw new IllegalStateException("foreign release");
   release(a,food);if(!available(b,food))throw new IllegalStateException("claim release");
   if(!l.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING))throw new IllegalStateException("scavenger fixture requires mobGriefing");
   if(!a.hasLineOfSight(food)||a.distanceToSqr(food)>2.25)throw new IllegalStateException("scavenger item visibility or reach");
   var prey=EntityType.SHEEP.create(l);if(prey==null)throw new IllegalStateException("scavenger prey fixture");try{FaunaInteractions.feedKill(a,prey,l);if(FaunaRuntime.hunger(a)!=80)throw new IllegalStateException("scavenger abstract kill credit must be zero");}finally{prey.discard();}
   if(!consumeActualFood(a,food))throw new IllegalStateException("scavenger accepted actual meal");
   if(FaunaRuntime.hunger(a)!=50)throw new IllegalStateException("scavenger exact hunger debit "+FaunaRuntime.hunger(a));
   if(food.isAlive()||FaunaBehavior.consume(b,food)||FaunaRuntime.hunger(b)!=80)throw new IllegalStateException("scavenger exhausted source cannot be eaten twice");
   wrong.discard();worldState.placed.add(floorKey);worldState.setDirty();
   if(!shelterSite(a,pos)){var box=a.getBoundingBox().deflate(.001);throw new IllegalStateException("covered shelter rejected: cover="+covered(l,pos,box)+" collision="+l.noCollision(a,box)+" floor="+l.getBlockState(pos.below())+" roof="+l.getBlockState(pos.above(2))+" policy="+shelter(a));}
   if(shelterSite(a,new BlockPos(29000000,250,29000000)))throw new IllegalStateException("unloaded shelter accepted");
   var roof=pos.above(2);l.setBlock(roof,Blocks.AIR.defaultBlockState(),2|16);if(shelterSite(a,pos))throw new IllegalStateException("open shelter rejected");l.setBlock(roof,Blocks.STONE.defaultBlockState(),2|16);
   l.setBlock(pos,Blocks.LAVA.defaultBlockState(),2|16);if(shelterSite(a,pos))throw new IllegalStateException("unsafe shelter rejected");
  }finally{if(food!=null){release(a,food);release(b,food);food.discard();}if(wrong!=null)wrong.discard();a.discard();b.discard();saved.forEach((q,state)->l.setBlock(q,state,2|16));if(floorWasPlaced)worldState.placed.add(floorKey);else worldState.placed.remove(floorKey);worldState.setDirty();if(old==null)FOOD.remove(key);else FOOD.put(key,old);if(policy==null)SHELTERS.remove(key);else SHELTERS.put(key,policy);}
 }
}
