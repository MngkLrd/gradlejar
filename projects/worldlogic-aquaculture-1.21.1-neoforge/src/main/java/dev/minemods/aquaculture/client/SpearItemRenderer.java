package dev.minemods.aquaculture.client;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
final class SpearItemRenderer extends BlockEntityWithoutLevelRenderer {
 private ModelPart mesh;private EntityModelSet models;
 private final SpearMesh.Payloads payloads=new SpearMesh.Payloads();
 SpearItemRenderer(){super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());}
 @Override public void renderByItem(ItemStack stack,ItemDisplayContext context,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
  var next=Minecraft.getInstance().getEntityModels();if(mesh==null||models!=next){models=next;mesh=next.bakeLayer(SpearMesh.LAYER);}
  pose.pushPose();
  // TFC javelin uses the trident origin and Y/Z flip. Shift our centered mesh
  // so its tip sits at model Y=0, equivalent to the trident's authored coordinate frame.
  pose.scale(1,-1,-1);pose.translate(0,25/16f,0);
  SpearMesh.draw(mesh,stack,pose,buffers,light,overlay,payloads);pose.popPose();
 }
}
