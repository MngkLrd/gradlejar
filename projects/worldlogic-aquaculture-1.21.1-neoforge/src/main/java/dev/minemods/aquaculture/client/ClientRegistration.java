package dev.minemods.aquaculture.client;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.minemods.aquaculture.*;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Cod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid=Aquaculture.MOD_ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class ClientRegistration {
 private static ModelLayerLocation layer(Species s){return new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,s.id()),"main");}
 @SubscribeEvent public static void extensions(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e){
  e.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions(){private SpearItemRenderer renderer;@Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer(){if(renderer==null)renderer=new SpearItemRenderer();return renderer;}},Aquaculture.STONE_SPEAR.get());
  var wholeFishRenderer=new WholeFishItemRenderer();
  var wholeFishExtension=new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions(){@Override public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer(){return wholeFishRenderer;}};
  for(Species s:Species.ALL){e.registerItem(wholeFishExtension,Aquaculture.RAW.get(s.id()).get());e.registerItem(wholeFishExtension,Aquaculture.COOKED_WHOLE.get(s.id()).get());}
 }
 @SubscribeEvent public static void itemProperties(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e){e.enqueueWork(()->{net.minecraft.client.renderer.item.ItemProperties.register(Aquaculture.STONE_SPEAR.get(),ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"throwing"),(stack,level,user,seed)->user!=null&&user.isUsingItem()&&user.getUseItem()==stack&&SpearSkewer.contents(stack).isEmpty()?1:0);net.minecraft.client.renderer.item.ItemProperties.register(Aquaculture.STONE_SPEAR.get(),ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"skewered"),(stack,level,user,seed)->!SpearSkewer.contents(stack).isEmpty()&&user!=null&&user.isUsingItem()&&user.getUseItem()==stack?1:0);});}
 @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e){
  e.registerLayerDefinition(SpearMesh.LAYER,SpearMesh::layer);
  for(MarineSpecies s:MarineSpecies.values())e.registerLayerDefinition(MarineRenderer.layer(s),()->MarineModel.layer(s));
  for(String style:RoeRenderer.STYLES)e.registerLayerDefinition(RoeRenderer.location(style),()->RoeRenderer.layer(style));
  for(var s:Species.ALL)e.registerLayerDefinition(layer(s),()->AquaFishModel.layer(FishVisualGeometry.get(s.id())));
 }
 @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
  for(MarineSpecies s:MarineSpecies.values())e.registerEntityRenderer(Aquaculture.MARINE.get(s).get(),ctx->new MarineRenderer(ctx,s));
  e.registerEntityRenderer(Aquaculture.ROE.get(),RoeRenderer::new);
  e.registerEntityRenderer(Aquaculture.SPEAR_PROJECTILE.get(),SpearRenderer::new);
  for(var s:Species.ALL)e.registerEntityRenderer(Aquaculture.TYPES.get(s.id()).get(),ctx->new RegionalFishRenderer(ctx,s));
 }
 private static final class RegionalFishRenderer extends MobRenderer<Cod,AquaFishModel>{
  private final Species s;private final FishVisualGeometry.Shape shape;private final ResourceLocation texture;
  RegionalFishRenderer(EntityRendererProvider.Context ctx,Species species){
   super(ctx,new AquaFishModel(ctx.bakeLayer(layer(species)),FishVisualGeometry.get(species.id())),.15f);
   s=species;shape=FishVisualGeometry.get(s.id());
   texture=ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"textures/entity/fish/"+s.id()+".png");
  }
  @Override public ResourceLocation getTextureLocation(Cod fish){return texture;}
  @Override protected void scale(Cod fish,PoseStack pose,float partial){
   float length=fish instanceof Fish f?f.visualLength(s):Fish.visualLengthOf(s,s.adultLength()*.8);
   float scale=length*16f/shape.pixels();pose.scale(scale,scale,scale);
  }
 }
}
