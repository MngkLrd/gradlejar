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
 @Unique private final ArrayDeque<WorldLogicAnimationClient.Scope> worldlogic$scopes=new ArrayDeque<>();
 @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At(value="INVOKE",target="Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",shift=At.Shift.AFTER))
 private void worldlogic$animate(LivingEntity e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
  var scope=WorldLogicAnimationClient.render(e,model,partial);if(scope!=null)worldlogic$scopes.push(scope);
 }
 @Inject(method="render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",at=@At("RETURN"))
 private void worldlogic$restore(LivingEntity e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
  if(!worldlogic$scopes.isEmpty())worldlogic$scopes.pop().close();
 }
}
