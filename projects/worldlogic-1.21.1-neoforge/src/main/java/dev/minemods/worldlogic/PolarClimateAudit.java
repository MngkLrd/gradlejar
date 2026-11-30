package dev.minemods.worldlogic;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import dev.minemods.worldlogic.api.WorldLogicApi;

/** Loaded-only diagnostic: no temperature override, weather mutation, or chunk generation. */
final class PolarClimateAudit{
 private PolarClimateAudit(){}
 private record Snow(int columns,int layers,int full,int ice){}
 private static int kind(BlockState b){
  if(b.is(Blocks.SNOW))return 1;
  if(b.is(Blocks.SNOW_BLOCK)||b.is(Blocks.POWDER_SNOW))return 2;
  if(b.is(Blocks.ICE)||b.is(Blocks.PACKED_ICE)||b.is(Blocks.BLUE_ICE))return 3;
  return 0;
 }
 private static Snow surface(ServerLevel l,BlockPos origin,int radius){
  int columns=0,layers=0,full=0,ice=0;
  for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
   int x=origin.getX()+dx,z=origin.getZ()+dz;
   var chunk=l.getChunkSource().getChunkNow(x>>4,z>>4);
   if(chunk==null)continue;columns++;
   int y=l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
   // Count each of the top two distinct block positions, including shallow snow.
   for(int yy=y-1;yy<=y;yy++){
    var pos=new BlockPos(x,yy,z);if(l.isOutsideBuildHeight(pos))continue;
    switch(kind(chunk.getBlockState(pos))){case 1->layers++;case 2->full++;case 3->ice++;default->{}}
   }
  }
  return new Snow(columns,layers,full,ice);
 }
 static String audit(ServerLevel l,BlockPos pos){
  var e=WorldLogicApi.environment(l,pos);
  if(e.isEmpty())return "CLIMATE_AUDIT unavailable";
  var env=e.orElseThrow();var biome=l.getBiome(pos);var climate=env.regionalClimate();
  double reference=climate.map(c->14+28*c.thermalIndex()-Math.max(-80,Math.min(160,pos.getY()-c.modeledSurfaceY()))*.065)
   .orElseGet(()->-12+32*biome.value().getBaseTemperature()-Math.max(0,pos.getY()-l.getSeaLevel())*.065);
  var season=WorldLogicApi.season(l,pos);var weather=WorldLogicApi.localWeather(l,pos);
  var snow=surface(l,pos,8);
  return String.format(Locale.ROOT,"CLIMATE_AUDIT seed=%d pos=%d,%d,%d biome=%s thermal=%.3f referenceC=%.2f season=%s seasonDeltaC=%.2f weather=%s weatherDeltaC=%.2f ambientC=%.2f covered=%s columns=%d snowLayers=%d snowBlocks=%d iceBlocks=%d",
   l.getSeed(),pos.getX(),pos.getY(),pos.getZ(),biome.unwrapKey().map(k->k.location().toString()).orElse("unknown"),
   climate.map(WorldLogicApi.RegionalClimate::thermalIndex).orElse(Double.NaN),reference,season.map(v->v.kind().name()).orElse("none"),season.map(WorldLogicApi.Season::temperatureOffsetC).orElse(0.0),
   weather.map(v->v.kind().name()).orElse("none"),weather.map(WorldLogicApi.LocalWeather::temperatureDeltaC).orElse(0.0),env.ambientCelsiusEstimate(),env.covered(),snow.columns(),snow.layers(),snow.full(),snow.ice());
 }
 static void verify(ServerLevel l){
  if(kind(Blocks.SNOW.defaultBlockState())!=1||kind(Blocks.SNOW_BLOCK.defaultBlockState())!=2||kind(Blocks.ICE.defaultBlockState())!=3||kind(Blocks.DIRT.defaultBlockState())!=0)
   throw new IllegalStateException("climate audit snow classification");
  if(!audit(l,new BlockPos(29000000,64,29000000)).equals("CLIMATE_AUDIT unavailable"))throw new IllegalStateException("climate audit unloaded rejection");
  var loaded=new BlockPos(4,110,4);if(!l.hasChunkAt(loaded))throw new IllegalStateException("climate audit fixture unavailable");
  var result=audit(l,loaded);if(!result.contains("ambientC=")||!result.contains("snowLayers=")||!result.contains("biome="))throw new IllegalStateException("climate audit loaded fields");
 }
}
