package dev.minemods.aquaculture.client;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.minemods.aquaculture.ThrownStoneSpear;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;
final class SpearRenderer extends EntityRenderer<ThrownStoneSpear> {
 private final ModelPart mesh;private final ItemRenderer items;
 SpearRenderer(EntityRendererProvider.Context c){super(c);mesh=c.bakeLayer(SpearMesh.LAYER);items=c.getItemRenderer();}
 @Override public ResourceLocation getTextureLocation(ThrownStoneSpear e){return SpearMesh.TEXTURE;}
 @Override public void render(ThrownStoneSpear e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light){
  var v=e.getDeltaMovement();double a=Math.toRadians(e.lodged()?e.getYRot():Mth.lerp(partial,e.yRotO,e.getYRot())),b=Math.toRadians(e.lodged()?e.getXRot():Mth.lerp(partial,e.xRotO,e.getXRot()));
  Vector3f dir=new Vector3f((float)(Math.sin(a)*Math.cos(b)),(float)Math.sin(b),(float)(Math.cos(a)*Math.cos(b)));
  if(!e.lodged()&&v.lengthSqr()>1e-8)dir.set((float)v.x,(float)v.y,(float)v.z).normalize();
  pose.pushPose();pose.mulPose(new Quaternionf().rotationTo(new Vector3f(0,-1,0),dir));
  if(e.lodged())pose.translate(0,1.15,0);
  SpearMesh.draw(mesh,e.getItem(),pose,buffers,light,OverlayTexture.NO_OVERLAY,items);pose.popPose();super.render(e,yaw,partial,pose,buffers,light);
 }
}
