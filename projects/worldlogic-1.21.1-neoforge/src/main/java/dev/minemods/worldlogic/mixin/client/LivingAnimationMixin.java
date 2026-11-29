package dev.minemods.worldlogic.mixin.client;
import java.util.ArrayDeque;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import dev.minemods.worldlogic.api.client.WorldLogicAnimationClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LivingEntityRenderer.class)
public abstract class LivingAnimationMixin{
 @Shadow protected EntityModel<?> model;
 @Unique private WorldLogicAnimationClient.Scope worldlogic$scope;
 @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("HEAD"))
 private void worldlogic$before(LivingEntity e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
  if(worldlogic$scope!=null){worldlogic$scope.close();worldlogic$scope=null;}
 }
 @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",shift=At.Shift.AFTER))
 private void worldlogic$animate(LivingEntity e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
  worldlogic$scope=WorldLogicAnimationClient.render(e,model,partial);
 }
 @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("RETURN"))
 private void worldlogic$restore(LivingEntity e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
  if(worldlogic$scope!=null){worldlogic$scope.close();worldlogic$scope=null;}
 }
}
