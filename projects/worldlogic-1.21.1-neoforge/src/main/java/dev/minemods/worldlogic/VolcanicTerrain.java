package dev.minemods.worldlogic;
import java.util.*;
import java.util.function.DoubleBinaryOperator;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.*;
/** Rare dormant volcanic landforms, on the existing tectonic noise. No dynamic
 * eruptions, lava flood, or modification of the immutable RC22 density router. */
public final class VolcanicTerrain{
 private VolcanicTerrain(){}
 static final int REGION=2048;
 record Volcano(int x,int z,int radius,int height,double skew,double phase){
  double distance(int px,int pz){return Math.hypot(px-x,pz-z);}
  double relief(int px,int pz){
   double dx=px-x,dz=pz-z,angle=Math.atan2(dz,dx);
   double r=Math.hypot(dx,dz)/(radius*(1+skew*Math.sin(angle*3+phase)+.055*Math.cos(angle*5-phase)));
   if(r>=1)return 0;
   // Broad cone, irregular summit rim and recessed crater; smooth outer toe.
   double flank=Math.pow(1-r,1.35);
   double crater=.54*(1-GeoModel.smooth(.03,.24,r));
   return height*Math.max(0,flank-crater)*GeoModel.smooth(0,.14,1-r);
  }
 }
 private record Search(List<Volcano> candidates,int attempts,int elevationRejected,int potentialRejected,int reliefRejected,boolean raritySkipped){}
 private record Placement(Volcano volcano,Search search,int riverRejected,int basinRejected,int heightRejected){}
 private record Scored(Volcano volcano,double score){}
 private static final Map<RandomState,Cache<Long,Placement>> PLANS=new WeakHashMap<>();
 private static synchronized Cache<Long,Placement> cache(RandomState s){return PLANS.computeIfAbsent(s,k->CacheBuilder.newBuilder().maximumSize(256).build());}
 static Search search(long seed,int gx,int gz,DoubleBinaryOperator elevation,DoubleBinaryOperator potential){
  var rng=new SplittableRandom(GeologyModel.hash(seed^0x4fc731ab28L,gx,0,gz));
  if(rng.nextDouble()>.68)return new Search(List.of(),0,0,0,0,true);
  int attempts=48,elevationRejected=0,potentialRejected=0,reliefRejected=0;
  var candidates=new ArrayList<Scored>();
  for(int i=0;i<attempts;i++){
   int x=gx*REGION+rng.nextInt(256,REGION-256),z=gz*REGION+rng.nextInt(256,REGION-256);
   int radius=rng.nextInt(44,76),height=rng.nextInt(25,43);
   double h=elevation.applyAsDouble(x,z);
   if(h<77||h>158){elevationRejected++;continue;}
   double tectonic=potential.applyAsDouble(x,z);
   if(tectonic<.69){potentialRejected++;continue;}
   boolean good=true;
   for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}}){
    double n=elevation.applyAsDouble(x+d[0]*radius,z+d[1]*radius);
    if(n<69||Math.abs(n-h)>29){good=false;break;}
   }
   if(!good){reliefRejected++;continue;}
   var volcano=new Volcano(x,z,radius,height,rng.nextDouble(.04,.13),rng.nextDouble(Math.PI*2));
   if(candidates.stream().noneMatch(c->c.volcano().distance(x,z)<256))
    candidates.add(new Scored(volcano,tectonic-Math.abs(h-112)*.001));
  }
  candidates.sort(Comparator.comparingDouble(Scored::score).reversed()
   .thenComparingInt(c->c.volcano().x()).thenComparingInt(c->c.volcano().z()));
  var selected=candidates.stream().limit(6).map(Scored::volcano).toList();
  return new Search(selected,attempts,elevationRejected,potentialRejected,reliefRejected,false);
 }
 static Optional<Volcano> plan(long seed,int gx,int gz,DoubleBinaryOperator elevation,DoubleBinaryOperator potential){
  return search(seed,gx,gz,elevation,potential).candidates().stream().findFirst();
 }
 static Optional<Volcano> select(List<Volcano> candidates,java.util.function.Predicate<Volcano> accepted){
  for(var candidate:candidates)if(accepted.test(candidate))return Optional.of(candidate);
  return Optional.empty();
 }
 private static boolean hasRiverConflict(NoiseBasedChunkGenerator gen,RandomState random,RegistryAccess access,Volcano v,int clearance){
  int minX=Math.floorDiv(v.x()-clearance,RegionalDrainage.SIZE),maxX=Math.floorDiv(v.x()+clearance,RegionalDrainage.SIZE);
  int minZ=Math.floorDiv(v.z()-clearance,RegionalDrainage.SIZE),maxZ=Math.floorDiv(v.z()+clearance,RegionalDrainage.SIZE);
  for(int rx=minX;rx<=maxX;rx++)for(int rz=minZ;rz<=maxZ;rz++){
   var net=RiverTerrain.regionalNetwork(gen,random,access,rx*RegionalDrainage.SIZE,rz*RegionalDrainage.SIZE);
   if(net.edges().stream().anyMatch(e->riverConflict(e,v.x(),v.z(),clearance)))return true;
  }
  return false;
 }
 private static boolean hasBasinConflict(NoiseBasedChunkGenerator gen,RandomState random,RegistryAccess access,Volcano v,int radius){
  for(int bx=Math.floorDiv(v.x()-radius,BasinTerrain.CELL);bx<=Math.floorDiv(v.x()+radius,BasinTerrain.CELL);bx++)
   for(int bz=Math.floorDiv(v.z()-radius,BasinTerrain.CELL);bz<=Math.floorDiv(v.z()+radius,BasinTerrain.CELL);bz++){
    var pool=BasinTerrain.at(gen,random,access,bx*BasinTerrain.CELL,bz*BasinTerrain.CELL).orElse(null);
    if(pool!=null&&v.distance(pool.x(),pool.z())<=radius+Math.sqrt(2)*pool.radius()+5)return true;
   }
  return false;
 }
 private static boolean validHeight(NoiseBasedChunkGenerator gen,RandomState random,Volcano v){
  var bounds=LevelHeightAccessor.create(gen.getMinY(),gen.getGenDepth());
  int sea=gen.getSeaLevel();
  int base=gen.getBaseHeight(v.x(),v.z(),Heightmap.Types.OCEAN_FLOOR_WG,bounds,random)-1;
  if(base<sea+10||base+v.height()>238)return false;
  for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1},{1,1},{-1,-1},{1,-1},{-1,1}}){
   int h=gen.getBaseHeight(v.x()+d[0]*v.radius(),v.z()+d[1]*v.radius(),Heightmap.Types.OCEAN_FLOOR_WG,bounds,random)-1;
   if(h<sea+5||Math.abs(h-base)>30)return false;
  }
  return true;
 }
 private static Placement placement(NoiseBasedChunkGenerator gen,RandomState random,RegistryAccess access,long seed,int x,int z){
  int gx=Math.floorDiv(x,REGION),gz=Math.floorDiv(z,REGION);long key=((long)gx<<32)^(gz&0xffffffffL);
  var model=GeoDensity.riverModel(random,access);
  try{return cache(random).get(key,()->{
   var search=search(seed,gx,gz,model::raw,model::volcanicPotential);
   int[] rejected=new int[3];
   var chosen=select(search.candidates(),candidate->{
    int radius=(int)Math.ceil(candidate.radius()*1.17)+12;
    if(hasRiverConflict(gen,random,access,candidate,radius+8)){rejected[0]++;return false;}
    if(hasBasinConflict(gen,random,access,candidate,radius)){rejected[1]++;return false;}
    if(!validHeight(gen,random,candidate)){rejected[2]++;return false;}
    return true;
   });
   return new Placement(chosen.orElse(null),search,rejected[0],rejected[1],rejected[2]);
  });}catch(java.util.concurrent.ExecutionException e){throw new IllegalStateException("volcanic region",e.getCause());}
 }
 static Optional<Volcano> at(NoiseBasedChunkGenerator gen,RandomState random,RegistryAccess access,long seed,int x,int z){
  return Optional.ofNullable(placement(gen,random,access,seed,x,z).volcano());
 }
 private static boolean riverConflict(RegionalDrainage.Edge edge,int x,int z,double clearance){
  // Edge.near is an axis-aligned broad phase. A long diagonal river can have
  // a bounding box over the volcano while its actual channel is far away.
  if(!edge.near(x,z,clearance))return false;
  var hit=edge.hit(x,z);
  return hit.distance()<=clearance+hit.bank()+Math.abs(edge.bend());
 }

 static int surfaceFloor(ChunkAccess c,int x,int z){return c.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,x,z)-1;}
 static boolean raise(ChunkAccess c,int x,int z,int floor,int amount,int sea){
  if(amount<=0||amount>43||floor<sea+5||floor+amount>238||floor+amount>=c.getMaxBuildHeight())return false;
  var p=new BlockPos.MutableBlockPos();
  if(!GeologyGeneration.rock(c.getBlockState(p.set(x,floor,z)))||!GeologyGeneration.rock(c.getBlockState(p.set(x,floor-1,z))))return false;
  for(int y=floor+1;y<=floor+amount;y++)if(!c.getBlockState(p.set(x,y,z)).isAir())return false;
  for(int y=floor+1;y<=floor+amount;y++){
   var b=Math.floorMod(y,8)<2?GroundMaterials.state("volcanic_tuff"):Blocks.BASALT.defaultBlockState();
   c.setBlockState(p.set(x,y,z),b,false);
  }
  return true;
 }
 public static void prepare(NoiseBasedChunkGenerator gen,RandomState random,RegistryAccess access,ChunkAccess c,long seed){
  if(!NaturalWaterGeneration.enabled(gen)||!LandscapeBlend.hasDryLand(c,gen.getSeaLevel()+5))return;
  int x0=c.getPos().getMinBlockX(),z0=c.getPos().getMinBlockZ(),sea=gen.getSeaLevel();
  var v=at(gen,random,access,seed,x0,z0).orElse(null);
  if(v==null||v.distance(x0+8,z0+8)>v.radius*1.2+16)return;
  for(int x=0;x<16;x++)for(int z=0;z<16;z++){
   int wx=x0+x,wz=z0+z,floor=surfaceFloor(c,x,z);
   int amount=(int)Math.round(v.relief(wx,wz));
   raise(c,wx,wz,floor,amount,sea);
  }
 }
 static String probe(ServerLevel l,BlockPos origin){
  if(!(l.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator g)||!NaturalWaterGeneration.enabled(g))return "VOLCANO_PROBE unavailable";
  var p=placement(g,l.getChunkSource().randomState(),l.registryAccess(),l.getSeed(),origin.getX(),origin.getZ());
  var s=p.search();
  String stats="attempts="+s.attempts()+" elevation_rejected="+s.elevationRejected()+" tectonic_rejected="+s.potentialRejected()
   +" relief_rejected="+s.reliefRejected()+" macro_candidates="+s.candidates().size()+" river_rejected="+p.riverRejected()
   +" basin_rejected="+p.basinRejected()+" height_rejected="+p.heightRejected()+" rarity_skipped="+s.raritySkipped();
  var v=p.volcano();
  return v==null?"VOLCANO_PROBE no_candidate "+stats:"VOLCANO_PROBE x="+v.x()+" z="+v.z()+" radius="+v.radius()+" height="+v.height()+" "+stats;
 }
 static void verify(){
  var v=new Volcano(0,0,60,35,.07,0);
  if(v.relief(0,0)>=v.relief(14,0)||v.relief(14,0)<=v.relief(40,0)||v.relief(100,0)!=0)throw new IllegalStateException("volcano crater/crest/toe");
  for(int x=-80;x<=80;x++)for(int z=-80;z<=80;z++)if(v.relief(x,z)<0||v.relief(x,z)>35)throw new IllegalStateException("volcano relief bounds");
  var diagonal=new RegionalDrainage.Edge(new RegionalDrainage.Node(-100,-100,100),new RegionalDrainage.Node(100,100,100),0,1,1,5,1,0,0);
  if(!diagonal.near(0,50,10)||riverConflict(diagonal,0,50,10)||!riverConflict(diagonal,0,0,10))
   throw new IllegalStateException("volcano river exclusion must use actual channel distance");
  int count=0;boolean fallback=false;
  for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
   var s=search(42,x,z,(px,pz)->100,(px,pz)->1);
   var a=s.candidates().stream().findFirst();if(!a.equals(plan(42,x,z,(px,pz)->100,(px,pz)->1)))throw new IllegalStateException("volcano deterministic");
   if(a.isPresent())count++;
   if(s.candidates().size()>1){
    var second=s.candidates().get(1);
    if(select(s.candidates(),candidate->candidate.equals(second)).equals(Optional.of(second)))fallback=true;
   }
   if(plan(42,x,z,(px,pz)->100,(px,pz)->0).isPresent()||plan(42,x,z,(px,pz)->50,(px,pz)->1).isPresent())throw new IllegalStateException("stable terrain/ocean negative control");
  }
  if(count==0||count>=81)throw new IllegalStateException("volcano region rarity fixture");
  if(!fallback)throw new IllegalStateException("volcano candidate fallback fixture");
 }
}
