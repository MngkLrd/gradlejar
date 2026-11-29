package dev.minemods.aquaculture.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.minemods.aquaculture.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import java.util.*;

final class WholeFishItemRenderer extends BlockEntityWithoutLevelRenderer{
 private EntityModelSet bakedFrom;private final Map<String,ModelPart> models=new HashMap<>();
 WholeFishItemRenderer(){super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());}
 private ModelPart model(Species s){
  var current=Minecraft.getInstance().getEntityModels();
  if(current!=bakedFrom){bakedFrom=current;models.clear();}
  return models.computeIfAbsent(s.id(),id->current.bakeLayer(new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,id),"main")));
 }
 @Override public void renderByItem(ItemStack stack,ItemDisplayContext context,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
  Species s=WholeFishCooking.species(stack);if(s==null)return;
  boolean cooked=stack.is(Aquaculture.COOKED_WHOLE.get(s.id()).get());
  ResourceLocation texture=ResourceLocation.fromNamespaceAndPath(Aquaculture.ID,"textures/entity/fish/"+(cooked?"cooked/":"")+s.id()+".png");
  ModelPart fish=model(s);fish.getAllParts().forEach(ModelPart::resetPose);
  float scale=switch(context){
   case GUI->.57f;case GROUND->.40f;case FIXED->.55f;
   case FIRST_PERSON_LEFT_HAND,FIRST_PERSON_RIGHT_HAND->.43f;
   case THIRD_PERSON_LEFT_HAND,THIRD_PERSON_RIGHT_HAND->.43f;
   default->.50f;
  };
  pose.pushPose();pose.translate(.5,.5,.5);
  if(context==ItemDisplayContext.GUI||context==ItemDisplayContext.FIXED)pose.mulPose(Axis.YP.rotationDegrees(-24));
  pose.scale(scale,-scale,-scale);
  // Aqua fish geometry is authored around model-space Y=20 pixels.
  pose.translate(0,-20f/16f,0);
  fish.render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(texture)),light,overlay,0xffffffff);
  pose.popPose();
 }
}
