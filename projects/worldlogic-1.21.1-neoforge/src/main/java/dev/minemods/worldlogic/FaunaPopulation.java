package dev.minemods.worldlogic;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Sparse conservative immigration. Unknown or partially loaded regions never count as empty. */
final class FaunaPopulation extends SavedData{
 static final long REVIEW=FaunaRuntime.DAY*3;
 private static final int SIZE=64,LIMIT=8192;
 private static final Map<ServerLevel,Integer> CURSOR=new WeakHashMap<>();
 private final Map<Long,Long> survey=new HashMap<>();
 static FaunaPopulation get(ServerLevel l){return l.getDataStorage().computeIfAbsent(new SavedData.Factory<>(FaunaPopulation::new,FaunaPopulation::load,null),"worldlogic_fauna_population");}
 static FaunaPopulation load(CompoundTag root,HolderLookup.Provider lookup){
  var d=new FaunaPopulation();for(Tag t:root.getList("survey",Tag.TAG_COMPOUND)){var n=(CompoundTag)t;if(d.survey.size()<LIMIT)d.survey.put(n.getLong("region"),n.getLong("due"));}return d;
 }
 @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider lookup){
  ListTag list=new ListTag();survey.forEach((k,v)->{var n=new CompoundTag();n.putLong("region",k);n.putLong("due",v);list.add(n);});root.put("survey",list);return root;
 }
 static long key(int x,int z){return ((long)Math.floorDiv(x,SIZE)<<32)^(Math.floorDiv(z,SIZE)&0xffffffffL);}
 static int origin(int x){return Math.floorDiv(x,SIZE)*SIZE;}
 static boolean ready(ServerLevel l,int x,int z){
  for(int dx=0;dx<SIZE;dx+=16)for(int dz=0;dz<SIZE;dz+=16){
   var p=new BlockPos(x+dx+8,l.getSeaLevel(),z+dz+8);
   if(!l.hasChunkAt(p)||!l.isPositionEntityTicking(p)||!l.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(p)))return false;
  }
  return true;
 }
 static boolean due(FaunaPopulation d,long key,long now){
  Long time=d.survey.get(key);
  if(time==null){if(d.survey.size()<LIMIT){d.survey.put(key,now+REVIEW);d.setDirty();}return false;}
  return now>=time;
 }
 static boolean distant(ServerLevel l,PathfinderMob m){
  boolean near=false;for(Player p:l.players()){if(p.isSpectator())continue;double dist=p.distanceToSqr(m);if(dist<48*48)return false;if(dist<=96*96){near=true;if(p.hasLineOfSight(m))return false;}}return near;
 }
 static boolean natural(ServerLevel l,BlockPos p){
  if(!l.hasChunkAt(p)||!l.isNaturalSpawningAllowed(p)||!l.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)||!l.getFluidState(p).isEmpty())return false;
  for(BlockPos q:BlockPos.betweenClosed(p.offset(-3,-1,-3),p.offset(3,2,3))){
   if(!l.hasChunkAt(q)||WorldState.placed(l,q)||l.getBlockState(q).is(net.minecraft.tags.BlockTags.FENCES)||l.getBlockState(q).is(net.minecraft.tags.BlockTags.WALLS))return false;
  }
  return true;
 }
 static void tick(LevelTickEvent.Post e){
  if(!(e.getLevel() instanceof ServerLevel l)||!FaunaRuntime.active(l)||!l.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)||l.getGameTime()%1200!=0||l.players().isEmpty())return;
  int i=CURSOR.merge(l,1,(a,b)->(a+1)&0x7fffffff);var player=l.players().get(i%l.players().size());if(player.isSpectator())return;
  int[] dx={64,-64,0,0,64,-64,64,-64},dz={0,0,64,-64,64,64,-64,-64};int dir=(i/l.players().size())%8;
  int x=origin(player.getBlockX()+dx[dir]),z=origin(player.getBlockZ()+dz[dir]);
  if(!ready(l,x,z))return;
  var d=get(l);long key=key(x,z),now=l.getGameTime();if(!due(d,key,now))return;
  d.survey.put(key,now+REVIEW);d.setDirty();
  var box=new AABB(x,l.getMinBuildHeight(),z,x+SIZE,l.getMaxBuildHeight(),z+SIZE);
  var residents=l.getEntitiesOfClass(Mob.class,box,a->a.isAlive()&&a.getType().getCategory()==MobCategory.CREATURE);
  if(residents.size()>=4)return;
  for(int attempt=0;attempt<12;attempt++){
   int px=x+8+l.random.nextInt(SIZE-16),pz=z+8+l.random.nextInt(SIZE-16);
   int y=l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,px,pz);var pos=new BlockPos(px,y,pz);
   if(!natural(l,pos))continue;
   List<EntityType<? extends Animal>> species=List.of(EntityType.COW,EntityType.SHEEP,EntityType.PIG,EntityType.CHICKEN);
   var type=species.get(l.random.nextInt(species.size()));
   if(residents.stream().anyMatch(a->a.getType()==type))continue;
   var id=net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
   if(!FaunaRuntime.habitat(l,pos,id).map(h->h.suitable()).orElse(false))continue;
   int count=0;for(int n=0;n<2;n++){
    BlockPos q=pos.offset(n*2,0,0);if(!natural(l,q)||!FaunaRuntime.habitat(l,q,id).map(h->h.suitable()).orElse(false)||!SpawnPlacements.isSpawnPositionOk(type,l,q)||!SpawnPlacements.checkSpawnRules(type,l,MobSpawnType.NATURAL,q,l.random))continue;
    var m=type.create(l);if(m==null)continue;m.moveTo(q.getX()+.5,q.getY(),q.getZ()+.5,0,0);
    if(!distant(l,m)||!m.checkSpawnRules(l,MobSpawnType.NATURAL)||!m.checkSpawnObstruction(l)||!l.noCollision(m))continue;
    if(!net.neoforged.neoforge.event.EventHooks.checkSpawnPosition(m,l,MobSpawnType.NATURAL))continue;
    net.neoforged.neoforge.event.EventHooks.finalizeMobSpawn(m,l,l.getCurrentDifficultyAt(q),MobSpawnType.NATURAL,null);
    if(!m.isSpawnCancelled()&&l.addFreshEntity(m))count++;
   }
   if(count>0)return;
  }
 }
 static void verify(ServerLevel l){
  var d=new FaunaPopulation();long key=key(-1,-1);
  if(origin(-1)!=-64||key(-1,-1)!=key(-64,-64)||key(0,0)==key||due(d,key,100)||due(d,key,100+REVIEW-1)||!due(d,key,100+REVIEW))throw new IllegalStateException("fauna regional survey cooldown");
  var loaded=load(d.save(new CompoundTag(),l.registryAccess()),l.registryAccess());
  if(due(loaded,key,100+REVIEW-1)||!due(loaded,key,100+REVIEW)||ready(l,29000000,29000000))throw new IllegalStateException("fauna saved survey / unknown region");
 }
}
