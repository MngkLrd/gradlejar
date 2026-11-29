package dev.minemods.primitive;
import java.util.*;
import java.util.function.Function;
import com.google.gson.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.*;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.geometry.*;
import net.minecraft.client.renderer.RenderType;

/** Baked facets keyed by the exact immutable shape. No per-frame mesh rebuilding. */
@EventBusSubscriber(modid=Primitive.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class FractureModel {
    @SubscribeEvent public static void wrap(ModelEvent.ModifyBakingResult e){
        var getter=e.getTextureGetter();var rocks=new EnumMap<StoneSource,TextureAtlasSprite>(StoneSource.class);
        for(var s:StoneSource.values())rocks.put(s,getter.apply(new Material(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS,s.texture)));
        var wood=getter.apply(new Material(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS,ResourceLocation.withDefaultNamespace("block/oak_planks")));
        var binding=getter.apply(new Material(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS,ResourceLocation.withDefaultNamespace("block/hay_block_side")));
        for(var s:StoneSource.values())wrapOne(e,s.blankId(),false,FractureGeometry.ToolKind.PICKAXE,rocks,wood,binding);
        for(var k:FractureGeometry.ToolKind.values())wrapOne(e,"flint_"+k.id(),true,k,rocks,wood,binding);
    }
    private record ModelKey(FractureGeometry.Shape shape,StoneSource source){}
    private static void wrapOne(ModelEvent.ModifyBakingResult e,String name,boolean hafted,FractureGeometry.ToolKind kind,Map<StoneSource,TextureAtlasSprite> rocks,TextureAtlasSprite wood,TextureAtlasSprite binding){
        var location=new ModelResourceLocation(Primitive.key(name),"inventory");
        e.getModels().computeIfPresent(location,(key,base)->{
            var cache=new LinkedHashMap<ModelKey,BakedModel>(16,.75f,true);
            var overrides=new ItemOverrides(){
                @Override public BakedModel resolve(BakedModel ignored,ItemStack stack,ClientLevel level,LivingEntity entity,int seed){
                    var shape=FractureData.read(stack).orElse(null);
                    if(shape==null)return base;
                    var source=StoneSource.of(stack);var rock=rocks.get(source);
                    if(missing(rock)||hafted&&(missing(wood)||missing(binding)))return base;
                    var modelKey=new ModelKey(shape,source);
                    synchronized(cache){
                        var existing=cache.get(modelKey);if(existing!=null)return existing;
                        var model=build(shape,hafted,kind,rock,wood,binding,base.getTransforms(),ItemOverrides.EMPTY);
                        cache.put(modelKey,model);if(cache.size()>128)cache.remove(cache.keySet().iterator().next());
                        return model;
                    }
                }
            };
            return new net.neoforged.neoforge.client.model.BakedModelWrapper<BakedModel>(base){
                @Override public ItemOverrides getOverrides(){return overrides;}
            };
        });
    }
    private static boolean missing(TextureAtlasSprite sprite){return sprite==null||sprite.contents().name().equals(net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getLocation());}
    private static BakedModel build(FractureGeometry.Shape s,boolean hafted,FractureGeometry.ToolKind kind,TextureAtlasSprite rock,TextureAtlasSprite wood,TextureAtlasSprite binding,ItemTransforms transforms,ItemOverrides overrides){
        var quads=new ArrayList<BakedQuad>();double scale=hafted?(kind==FractureGeometry.ToolKind.SWORD?.39:.36):.49;
        boolean blade=hafted&&kind==FractureGeometry.ToolKind.SWORD;
        var offset=new FractureGeometry.V(.5,hafted?.68:.5,.5);
        var mesh=FractureGeometry.mesh(s);
        double swordMount=mesh.min().x()+(mesh.max().x()-mesh.min().x())*.19;
        if(blade)offset=new FractureGeometry.V(.5,.32-swordMount*scale,.5);
        final var origin=offset;
        // Hoe turns the broad edge into a horizontal working blade; no geometry substitution.
        boolean hoe=hafted&&kind==FractureGeometry.ToolKind.HOE;
        java.util.function.Function<FractureGeometry.V,FractureGeometry.V> rotate=v->blade?new FractureGeometry.V(-v.y(),v.x(),v.z()):hoe?new FractureGeometry.V(v.x(),-v.z(),v.y()):v;
        java.util.function.Function<FractureGeometry.V,FractureGeometry.V> point=v->rotate.apply(v).mul(scale).add(origin);
        for(var f:FractureGeometry.mesh(s).faces()){
            var v=f.vertices();for(int i=1;i+1<v.size();i++)triangle(quads,point.apply(v.getFirst()),point.apply(v.get(i)),point.apply(v.get(i+1)),rotate.apply(f.normal()),rock);
        }
        var faces=FractureGeometry.mesh(s).faces();
        for(var crack:FractureGeometry.crackSegments(s)){
            var face=faces.stream().filter(f->f.plane()==crack.face()).findFirst().orElseThrow();
            var n=rotate.apply(face.normal());var a=point.apply(crack.a()).add(n.mul(.0008));var b=point.apply(crack.b()).add(n.mul(.0008));
            var width=n.cross(b.sub(a)).unit().mul(.0015+.0015*crack.severity()/1000d);
            quad(quads,List.of(a.sub(width),b.sub(width),b.add(width),a.add(width)),n,rock,0xff554940);
        }
        if(hafted){
            if(blade){box(quads,.455,.06,.455,.545,.34,.545,wood);box(quads,.40,.29,.43,.60,.36,.57,binding);}
            else{box(quads,.45,.07,.45,.55,.69,.55,wood);box(quads,.422,.61,.42,.578,.73,.58,binding);}
        }
        return new Baked(List.copyOf(quads),rock,transforms,overrides);
    }
    private static void box(List<BakedQuad> out,double x,double y,double z,double X,double Y,double Z,TextureAtlasSprite sprite){
        var v=List.of(new FractureGeometry.V(x,y,z),new FractureGeometry.V(X,y,z),new FractureGeometry.V(X,Y,z),new FractureGeometry.V(x,Y,z),new FractureGeometry.V(x,y,Z),new FractureGeometry.V(X,y,Z),new FractureGeometry.V(X,Y,Z),new FractureGeometry.V(x,Y,Z));
        for(int[] f:new int[][]{{0,3,2,1},{4,5,6,7},{0,1,5,4},{3,7,6,2},{0,4,7,3},{1,2,6,5}}){
            var a=v.get(f[0]);var b=v.get(f[1]);var c=v.get(f[2]);var d=v.get(f[3]);var n=b.sub(a).cross(c.sub(a)).unit();quad(out,List.of(a,b,c,d),n,sprite);
        }
    }
    private static void triangle(List<BakedQuad> out,FractureGeometry.V a,FractureGeometry.V b,FractureGeometry.V c,FractureGeometry.V n,TextureAtlasSprite sprite){quad(out,List.of(a,b,c,c),n,sprite);}
    private static void quad(List<BakedQuad> out,List<FractureGeometry.V> points,FractureGeometry.V n,TextureAtlasSprite sprite){
        quad(out,points,n,sprite,0xffffffff);
    }
    private static void quad(List<BakedQuad> out,List<FractureGeometry.V> points,FractureGeometry.V n,TextureAtlasSprite sprite,int color){
        int[] data=new int[32];int normal=((int)(n.x()*127)&255)|(((int)(n.y()*127)&255)<<8)|(((int)(n.z()*127)&255)<<16);
        Direction dir=Direction.getNearest(n.x(),n.y(),n.z());int j=0;
        for(var v:points){
            double u=dir.getAxis()==Direction.Axis.X?v.z():v.x(),vv=dir.getAxis()==Direction.Axis.Y?v.z():1-v.y();
            data[j++]=Float.floatToRawIntBits((float)v.x());data[j++]=Float.floatToRawIntBits((float)v.y());data[j++]=Float.floatToRawIntBits((float)v.z());data[j++]=color;
            data[j++]=Float.floatToRawIntBits(sprite.getU((float)Math.max(0,Math.min(1,u))));data[j++]=Float.floatToRawIntBits(sprite.getV((float)Math.max(0,Math.min(1,vv))));data[j++]=0;data[j++]=normal;
        }
        out.add(new BakedQuad(data,-1,dir,sprite,true));
    }
    private record Baked(List<BakedQuad> quads,TextureAtlasSprite sprite,ItemTransforms transforms,ItemOverrides overrides) implements IDynamicBakedModel{
        public boolean useAmbientOcclusion(){return false;}public boolean isGui3d(){return true;}public boolean usesBlockLight(){return true;}public boolean isCustomRenderer(){return false;}
        public TextureAtlasSprite getParticleIcon(){return sprite;}public ItemOverrides getOverrides(){return overrides;}public ItemTransforms getTransforms(){return transforms;}
        public List<BakedQuad> getQuads(BlockState block,Direction side,RandomSource random,ModelData modelData,RenderType type){return side==null?quads:List.of();}
    }
}
