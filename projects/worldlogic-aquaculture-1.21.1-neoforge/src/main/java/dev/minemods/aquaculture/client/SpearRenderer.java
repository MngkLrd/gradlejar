package dev.minemods.aquaculture.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.minemods.aquaculture.ThrownStoneSpear;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
final class SpearRenderer extends EntityRenderer<ThrownStoneSpear> {
 private final ItemRenderer items;
 SpearRenderer(EntityRendererProvider.Context context){super(context);items=context.getItemRenderer();}
 @Override public ResourceLocation getTextureLocation(ThrownStoneSpear entity){return ResourceLocation.withDefaultNamespace("textures/atlas/blocks.png");}
 @Override public void render(ThrownStoneSpear e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
  var motion=e.getDeltaMovement();pose.pushPose();
  pose.mulPose(Axis.YP.rotationDegrees((float)Math.toDegrees(Math.atan2(motion.x,motion.z))));
  pose.mulPose(Axis.XP.rotationDegrees((float)-Math.toDegrees(Math.atan2(motion.y,motion.horizontalDistance()))));
  pose.mulPose(Axis.XP.rotationDegrees(90));pose.mulPose(Axis.ZP.rotationDegrees(45));pose.scale(1.35f,1.35f,1.35f);
  items.renderStatic(e.getItem(),ItemDisplayContext.FIXED,light,OverlayTexture.NO_OVERLAY,pose,buffers,e.level(),e.getId());
  pose.popPose();super.render(e,yaw,partial,pose,buffers,light);
 }
}
