package dev.minemods.aquaculture.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.minemods.aquaculture.*;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
final class SpearMesh {
 static final ResourceLocation TEXTURE=ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"textures/entity/stone_spear.png");
 static final ModelLayerLocation LAYER=new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"stone_spear"),"main");
 static LayerDefinition layer(){
  var mesh=new MeshDefinition();var root=mesh.getRoot();
  root.addOrReplaceChild("shaft",CubeListBuilder.create().texOffs(0,0).addBox(-1,-12,-1,2,24,2),PartPose.ZERO);
  root.addOrReplaceChild("binding",CubeListBuilder.create().texOffs(12,0).addBox(-1.5f,-15,-1.5f,3,4,3),PartPose.ZERO);
  root.addOrReplaceChild("head",CubeListBuilder.create().texOffs(24,0).addBox(-2.5f,-18,-1,5,3,2),PartPose.ZERO);
  root.addOrReplaceChild("bevel",CubeListBuilder.create().texOffs(40,0).addBox(-1.5f,-21,-1,3,3,2),PartPose.ZERO);
  root.addOrReplaceChild("point",CubeListBuilder.create().texOffs(52,0).addBox(-.5f,-23,-.5f,1,2,1),PartPose.ZERO);
  return LayerDefinition.create(mesh,64,32);
 }
 static void draw(ModelPart mesh,ItemStack stack,PoseStack pose,MultiBufferSource buffers,int light,int overlay,ItemRenderer items){
  mesh.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),light,overlay);
  int slot=0;
  for(ItemStack fish:SpearSkewer.contents(stack)){
   pose.pushPose();pose.translate(0,-.55+slot*.42,0);
   pose.mulPose(Axis.YP.rotationDegrees(slot*70));pose.mulPose(Axis.ZP.rotationDegrees(25));pose.scale(.68f,.68f,.68f);
   items.renderStatic(fish,ItemDisplayContext.FIXED,light,overlay,pose,buffers,null,slot++);pose.popPose();
  }
 }
}
