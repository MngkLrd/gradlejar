package dev.minemods.worldlogic.mixin.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import dev.minemods.worldlogic.api.client.WorldLogicAnimationClient;
import dev.minemods.worldlogic.TreeDescentSync;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
/** Additive hand-root transform inside vanilla's own push/pop scope. Never forces hidden arms. */
@Mixin(ItemInHandRenderer.class)
public abstract class FirstPersonAnimationMixin{
 @Inject(method="renderArmWithItem",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",ordinal=0,shift=At.Shift.AFTER))
 private void worldlogic$handClip(AbstractClientPlayer player,float partial,float pitch,InteractionHand hand,float swing,ItemStack item,float equip,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci){
  if(TreeDescentSync.clientGripping(player))return;
  String bone=hand==InteractionHand.MAIN_HAND?"main_hand":"off_hand";
  WorldLogicAnimationClient.sample(player,bone,partial).ifPresent(p->{
   pose.translate(p.x()/16f,p.y()/16f,p.z()/16f);
   pose.mulPose(Axis.XP.rotation(p.rx()));pose.mulPose(Axis.YP.rotation(p.ry()));pose.mulPose(Axis.ZP.rotation(p.rz()));
   pose.scale(Math.max(.05f,1+p.sx()),Math.max(.05f,1+p.sy()),Math.max(.05f,1+p.sz()));
  });
 }
}
