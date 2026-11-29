package dev.minemods.aquaculture.client;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
final class SpearItemRenderer extends BlockEntityWithoutLevelRenderer {
 SpearItemRenderer(){super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());}
 @Override public void renderByItem(ItemStack stack,ItemDisplayContext context,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
  var mc=Minecraft.getInstance();var mesh=mc.getEntityModels().bakeLayer(SpearMesh.LAYER);
  pose.pushPose();pose.translate(.5,.5,.5);SpearMesh.draw(mesh,stack,pose,buffers,light,overlay,mc.getItemRenderer());pose.popPose();
 }
}
