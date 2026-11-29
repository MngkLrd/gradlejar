package dev.minemods.aquaculture.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.minemods.aquaculture.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import java.util.*;

final class SpearMesh {
 static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"textures/entity/stone_spear.png");
 static final ModelLayerLocation LAYER=new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"stone_spear"),"main");
 static LayerDefinition layer(){
  var mesh=new MeshDefinition();var root=mesh.getRoot();
  root.addOrReplaceChild("shaft",CubeListBuilder.create().texOffs(0,0).addBox(-.5f,-18,-.5f,1,32,1),PartPose.ZERO);
  root.addOrReplaceChild("binding",CubeListBuilder.create().texOffs(8,0).addBox(-1,-19,-1,2,4,2),PartPose.ZERO);
  root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(20,0).addBox(-1.5f,-22,-.5f,3,4,1),PartPose.ZERO);
  root.addOrReplaceChild("bevel",CubeListBuilder.create().texOffs(32,0).addBox(-1,-24,-.5f,2,2,1),PartPose.ZERO);
  root.addOrReplaceChild("point",CubeListBuilder.create().texOffs(40,0).addBox(-.5f,-25,-.5f,1,1,1),PartPose.ZERO);
  return LayerDefinition.create(mesh,64,64);
 }
 /** Existing actual species meshes, baked lazily; no live mobs or item sprites on the shaft. */
 static final class Payloads{
  private EntityModelSet models;
  private final Map<String,ModelPart> fish=new HashMap<>();
  ModelPart model(Species s){
   var next=Minecraft.getInstance().getEntityModels();if(models!=next){models=next;fish.clear();}
   return fish.computeIfAbsent(s.id(),id->models.bakeLayer(new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,id),"main")));
  }
 }
 static void draw(ModelPart mesh,ItemStack stack,PoseStack pose,MultiBufferSource buffers,int light,int overlay,Payloads payloads){
  mesh.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),light,overlay);
  int slot=0;
  for(ItemStack item:SpearSkewer.contents(stack)){
   Species s=WholeFishCooking.species(item);if(s==null)continue;
   var shape=FishVisualGeometry.get(s.id());var body=shape.parts().getFirst();var model=payloads.model(s);
   model.getAllParts().forEach(ModelPart::resetPose);
   var tag=item.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
   double length=tag.getDouble("wl_fish_length_m");if(!Double.isFinite(length)||length<=0)length=s.adultLength()*.75;
   float display=(float)Math.max(.27,Math.min(.56,length));
   float scale=display*16f/shape.pixels();
   boolean cooked=item.is(Aquaculture.COOKED_WHOLE.get(s.id()).get());
   var texture=ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"textures/entity/fish/"+(cooked?"cooked/":"")+s.id()+".png");
   pose.pushPose();
   // Fish length axis is local Z and broad flank faces local X, perpendicular to shaft Y.
   // TFC/trident hand transform turns that flank towards the first-person camera.
   pose.translate(0,-.79+slot*.46,0);
   // Fish length runs across the spear, with its broad flank facing the player.
   pose.mulPose(Axis.YP.rotationDegrees(slot%2==0?90:-90));
   pose.mulPose(Axis.XP.rotationDegrees(slot==1?12:-8));
   pose.scale(scale,scale,scale);
   pose.translate(-body.ox()/16f,-body.oy()/16f,-body.oz()/16f);
   model.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(texture)),light,overlay,0xffffffff);
   pose.popPose();slot++;
  }
 }
}
