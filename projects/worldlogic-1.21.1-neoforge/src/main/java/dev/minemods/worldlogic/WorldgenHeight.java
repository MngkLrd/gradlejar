package dev.minemods.worldlogic;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
/**
 * Heightmap.getHeight returns the first available Y, not the highest occupied block.
 * Keep both coordinates explicit so terrain writers never treat air/water as solid.
 */
final class WorldgenHeight {
 private WorldgenHeight(){}
 static int firstFreeY(ChunkAccess chunk,Heightmap.Types type,int x,int z){
  return chunk.getHeight(type,x,z);
 }
 static int highestTakenY(ChunkAccess chunk,Heightmap.Types type,int x,int z){
  return firstFreeY(chunk,type,x,z)-1;
 }
 static int surfaceY(ChunkAccess chunk,int x,int z){
  return highestTakenY(chunk,Heightmap.Types.OCEAN_FLOOR_WG,x,z);
 }
}
