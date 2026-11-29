package dev.minemods.worldlogic;

import java.util.HashMap;
import java.util.Set;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** Material-only correction before vegetation and structures. The biome quart
 * selects climate, never the outline of an exposed tropical beach. */
public final class TropicalShore {
 private TropicalShore(){}
 private static final Set<String> LAND=Set.of("dry_savanna","humid_savanna","tropical_sandy_coast");
 private static boolean sand(BlockState b){return b.is(Blocks.SAND)||b.is(Blocks.RED_SAND)||GroundMaterials.is(b,"white_sand");}
 private static boolean sandstone(BlockState b){return b.is(Blocks.SANDSTONE)||b.is(Blocks.RED_SANDSTONE);}
 private static boolean volcanic(BlockState b){return GroundMaterials.is(b,"volcanic_sand")||GroundMaterials.is(b,"volcanic_ash")||GroundMaterials.volcanicRock(b);}
 static boolean beach(long seed,int x,int z,int floor,int sea,BiPredicate<Integer,Integer> water){
  if(floor<sea-1||floor>sea+3)return false;
  // A low-frequency continuous width field, not a random per-block mask.
  double width=2.5+3*CoastalTerrain.noise(seed^0x617c5ad7L,x,z,27);
  int radius=(int)Math.ceil(width);
  for(int dz=-radius;dz<=radius;dz++)for(int dx=-radius;dx<=radius;dx++)
   if(dx*dx+dz*dz<=width*width&&water.test(x+dx,z+dz))return true;
  return false;
 }
 static void paint(ChunkAccess c,int x,int y,int z,String biome,boolean wet,boolean beach){
  var p=new BlockPos.MutableBlockPos();
  var top=c.getBlockState(p.set(x,y,z));
  var below=c.getBlockState(p.set(x,y-1,z));
  if(volcanic(top)||volcanic(below)||below.isAir()||!below.getFluidState().isEmpty())return;
  boolean sandy=sand(top)||sandstone(top);
  if(wet){
   // Normalize actual shallow warm sand only; keep coral, rock, clay and gravel.
   if(sand(top))c.setBlockState(p.set(x,y,z),GroundMaterials.state("white_sand"),false);
   else return;
  }else if(beach){
   if(!sandy&&!GroundMaterials.topSoil(top))return;
   c.setBlockState(p.set(x,y,z),GroundMaterials.state("white_sand"),false);
  }else{
   if(!sandy)return;
   c.setBlockState(p.set(x,y,z),Blocks.GRASS_BLOCK.defaultBlockState(),false);
  }
  // Normalize the shallow sandy horizon as well, without touching deeper geology.
  for(int dy=1;dy<=3&&y-dy>c.getMinBuildHeight()+5;dy++){
   var old=c.getBlockState(p.set(x,y-dy,z));
   if(!sand(old)&&!sandstone(old))break;
   var support=c.getBlockState(p.set(x,y-dy-1,z));
   if(support.isAir()||!support.getFluidState().isEmpty()||volcanic(support))break;
   var replacement=wet||beach?GroundMaterials.state("white_sand"):GroundMaterials.state(biome.equals("humid_savanna")?"laterite":"sandy_loam");
   c.setBlockState(p.set(x,y-dy,z),replacement,false);
  }
 }
 public static void decorate(NoiseBasedChunkGenerator gen,RandomState random,ChunkAccess c,long seed){
  if(!NaturalWaterGeneration.enabled(gen))return;
  int sea=gen.getSeaLevel(),x0=c.getPos().getMinBlockX(),z0=c.getPos().getMinBlockZ();
  var cache=new HashMap<Long,Boolean>();
  // The same noise height query is used on both sides of a chunk boundary.
  // Never read mutable neighbor feature stages or force neighboring chunks.
  BiPredicate<Integer,Integer> water=(x,z)->cache.computeIfAbsent(((long)x<<32)^(z&0xffffffffL),
    k->gen.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,c,random)<sea);
  var p=new BlockPos.MutableBlockPos();
  for(int x=0;x<16;x++)for(int z=0;z<16;z++){
   int wx=x0+x,wz=z0+z,h=c.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x,z);
   if(h<=c.getMinBuildHeight()+6||h>=c.getMaxBuildHeight()-2)continue;
   var id=c.getNoiseBiome(wx>>2,Math.max(h,sea-1)>>2,wz>>2).unwrapKey().orElseThrow().location();
   if(!id.getNamespace().equals("worldlogic"))continue;
   String biome=id.getPath();
   boolean land=LAND.contains(biome),warmOcean=ReefTerrain.warm(biome);
   if(!land&&!warmOcean)continue;
   var top=c.getBlockState(p.set(wx,h,wz));
   var above=c.getBlockState(p.set(wx,h+1,wz));
   if(above.getFluidState().is(FluidTags.WATER)){
    if(h>=sea-20)paint(c,wx,h,wz,biome,true,false);
    continue;
   }
   if(!land||!above.isAir())continue;
   if(!sand(top)&&!sandstone(top)&&(!GroundMaterials.topSoil(top)||h>sea+3||h<sea-1))continue;
   paint(c,wx,h,wz,biome,false,beach(seed,wx,wz,h,sea,water));
  }
 }
}
