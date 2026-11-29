package dev.minemods.worldlogic;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import dev.minemods.worldlogic.api.WorldLogicApi;
import dev.minemods.worldlogic.api.WorldLogicFauna.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

/** Shared abstract edible grass reserve, not literal biomass. Only touched cells are stored.
 * No vegetation blocks destroyed; no scans, chunk tickets, or per-tick regeneration tasks. */
final class FaunaForage extends SavedData{
 static final int CAPACITY=24,LIMIT=16384,MAX_INTERVAL=1200;
 record Patch(int remaining,long time,int interval){}
 private final LinkedHashMap<Long,Patch> cells=new LinkedHashMap<>();
 static FaunaForage get(ServerLevel l){return l.getDataStorage().computeIfAbsent(new SavedData.Factory<>(FaunaForage::new,FaunaForage::load,null),"worldlogic_fauna_forage");}
 static long key(BlockPos p){return new BlockPos(Math.floorDiv(p.getX(),4),Math.floorDiv(p.getY(),4),Math.floorDiv(p.getZ(),4)).asLong();}
 static int reserve(Patch p,long now){return p==null?CAPACITY:(int)Math.min(CAPACITY,p.remaining()+Math.max(0,now-p.time())/Math.max(1,p.interval()));}
 static FaunaForage load(CompoundTag root,HolderLookup.Provider lookup){
  var d=new FaunaForage();for(Tag t:root.getList("patches",Tag.TAG_COMPOUND)){
   var n=(CompoundTag)t;if(d.cells.size()>=LIMIT)break;d.cells.put(n.getLong("p"),new Patch(Math.max(0,Math.min(CAPACITY,n.getInt("v"))),Math.max(0,n.getLong("t")),Math.max(300,Math.min(MAX_INTERVAL,n.getInt("r")))));
  }return d;
 }
 @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider lookup){
  var list=new ListTag();cells.forEach((k,v)->{var n=new CompoundTag();n.putLong("p",k);n.putInt("v",v.remaining());n.putLong("t",v.time());n.putInt("r",v.interval());list.add(n);});root.put("patches",list);return root;
 }
 private static final Map<ResourceLocation,ForageProfile> SOURCES=new java.util.concurrent.ConcurrentHashMap<>();
 static void register(ResourceLocation species,ForageProfile p){
  Objects.requireNonNull(species);Objects.requireNonNull(p);
  if(FaunaRuntime.profile(species).isEmpty()||species.getNamespace().equals("minecraft")||species.getNamespace().equals("worldlogic"))throw new IllegalArgumentException("Addon species required");
  var old=SOURCES.putIfAbsent(species,p);if(old!=null&&!old.equals(p))throw new IllegalArgumentException("Conflicting forage profile "+species);
 }
 static boolean matches(ForageProfile p,BlockState ground,BlockState cover){
  var g=BuiltInRegistries.BLOCK.getKey(ground.getBlock());var c=BuiltInRegistries.BLOCK.getKey(cover.getBlock());
  boolean snow=cover.is(Blocks.SNOW)||cover.is(Blocks.SNOW_BLOCK);
  return p.sources().stream().anyMatch(a->a.substrate().equals(g)&&(!snow||a.allowSnow())&&a.cover().map(c::equals).orElse(true));
 }
 static boolean substrate(ServerLevel l,BlockPos ground,ResourceLocation species){
  if(l.isOutsideBuildHeight(ground)||!l.hasChunkAt(ground))return false;
  var p=species==null?null:SOURCES.get(species);var state=l.getBlockState(ground);
  if(p==null)return state.is(Blocks.GRASS_BLOCK);
  var above=ground.above();return !l.isOutsideBuildHeight(above)&&l.hasChunkAt(above)&&matches(p,state,l.getBlockState(above));
 }
 static int available(ServerLevel l,BlockPos ground){return available(l,ground,null);}
 static int available(ServerLevel l,BlockPos ground,ResourceLocation species){
  if(!substrate(l,ground,species))return 0;
  var d=get(l);return reserve(d.cells.get(key(ground)),l.getGameTime());
 }
 private void prune(long now){
  // Insertion order is consumption order. Retire only completely recovered entries.
  var it=cells.entrySet().iterator();for(int i=0;i<16&&it.hasNext();i++){var e=it.next();if(now-e.getValue().time()<CAPACITY*(long)MAX_INTERVAL)break;it.remove();setDirty();}
 }
 boolean take(long key,long now,int interval){
  int stock=reserve(cells.get(key),now);if(stock<=0)return false;
  if(!cells.containsKey(key)&&cells.size()>=LIMIT){prune(now);if(cells.size()>=LIMIT)return false;}
  var previous=cells.remove(key);
  // Preserve partial regrowth progress during frequent grazing at the same seasonal rate.
  long base=previous!=null&&stock<CAPACITY&&previous.interval()==interval?now-Math.max(0,now-previous.time())%interval:now;
  cells.put(key,new Patch(stock-1,base,interval));setDirty();return true;
 }
 static boolean graze(ServerLevel l,BlockPos ground){return graze(l,ground,null);}
 static boolean graze(ServerLevel l,BlockPos ground,ResourceLocation species){
  if(available(l,ground,species)<=0)return false;
  // Rate follows last sampled season; not a claim of plant physiology.
  int interval=WorldLogicApi.season(l,ground).map(s->switch(s.kind()){
   case SPRING->400;case SUMMER->600;case AUTUMN->800;case WINTER->1200;default->600;
  }).orElse(600);
  return get(l).take(key(ground),l.getGameTime(),interval);
 }
 static void verify(ServerLevel l){
  var tundra=new ForageProfile(Set.of(new ForageSource(BuiltInRegistries.BLOCK.getKey(Blocks.DIRT),Optional.empty(),true)));
  var grassOnly=new ForageProfile(Set.of(new ForageSource(BuiltInRegistries.BLOCK.getKey(Blocks.GRASS_BLOCK),Optional.empty(),false)));
  var moss=new ForageProfile(Set.of(new ForageSource(BuiltInRegistries.BLOCK.getKey(Blocks.DIRT),Optional.of(BuiltInRegistries.BLOCK.getKey(Blocks.MOSS_CARPET)),false)));
  if(!matches(tundra,Blocks.DIRT.defaultBlockState(),Blocks.SNOW.defaultBlockState())||matches(grassOnly,Blocks.DIRT.defaultBlockState(),Blocks.SNOW.defaultBlockState())||matches(grassOnly,Blocks.GRASS_BLOCK.defaultBlockState(),Blocks.SNOW.defaultBlockState())||!matches(moss,Blocks.DIRT.defaultBlockState(),Blocks.MOSS_CARPET.defaultBlockState())||matches(moss,Blocks.DIRT.defaultBlockState(),Blocks.AIR.defaultBlockState()))throw new IllegalStateException("species forage substrate/cover/snow");
  var d=new FaunaForage();long k=key(new BlockPos(-1,64,-1));
  if(k!=key(new BlockPos(-4,67,-4))||k==key(new BlockPos(0,64,-1)))throw new IllegalStateException("forage cell boundary");
  for(int i=0;i<CAPACITY;i++)if(!d.take(k,100,600))throw new IllegalStateException("forage debit "+i);
  if(d.take(k,100,600)||reserve(d.cells.get(k),699)!=0||reserve(d.cells.get(k),700)!=1)throw new IllegalStateException("finite forage recovery");
  var partial=new FaunaForage();
  partial.take(k,100,600);partial.take(k,300,600);partial.take(k,500,600);
  if(reserve(partial.cells.get(k),700)!=CAPACITY-2)throw new IllegalStateException("partial regrowth not reset by repeated grazing");
  var loaded=load(d.save(new CompoundTag(),l.registryAccess()),l.registryAccess());
  if(reserve(loaded.cells.get(k),100)!=0||!loaded.take(k,700,600)||loaded.take(k,700,600))throw new IllegalStateException("forage save/reload and shared debit");
 }
}
