package dev.minemods.excavation.mixin.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.minemods.excavation.MiningAnimationClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemInHandRenderer.class)
public abstract class MiningHandMixin{
    @Shadow protected abstract void renderPlayerArm(PoseStack stack,MultiBufferSource buffers,int light,float equip,float swing,HumanoidArm arm);
    // The vanilla empty offhand is replaced by a supporting arm, without hiding held shields/items.
    @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true)
    private void excavation$supportHand(AbstractClientPlayer player,float partial,float pitch,InteractionHand hand,float swing,ItemStack item,float equip,PoseStack stack,MultiBufferSource buffers,int light,CallbackInfo ci){
        if(player.isInvisible()||!player.getOffhandItem().isEmpty())return;
        var pose=MiningAnimationClient.pose(player);if(pose==null||pose.weight()<.05f)return;
        if(hand==InteractionHand.OFF_HAND){ci.cancel();return;}
        var support=dev.minemods.excavation.MiningMotion.support(pose);
        HumanoidArm off=player.getMainArm().getOpposite();
        float sign=player.getMainArm()==HumanoidArm.RIGHT?1:-1,w=support.weight();
        stack.pushPose();
        stack.translate(sign*.34*w,-.08*w,support.reach()*w);
        stack.mulPose(Axis.XP.rotationDegrees(support.pitch()*.6f*w));
        stack.mulPose(Axis.YP.rotationDegrees(sign*support.yaw()*.6f*w));
        renderPlayerArm(stack,buffers,light,equip,0,off);
        stack.popPose();
    }
    @Inject(method="applyItemArmAttackTransform",at=@At("HEAD"),cancellable=true)
    private void excavation$miningArc(PoseStack stack,HumanoidArm arm,float swing,CallbackInfo ci){
        var player=Minecraft.getInstance().player;
        if(player==null||arm!=player.getMainArm())return;
        var pose=MiningAnimationClient.pose(player);if(pose==null)return;
        float sign=arm==HumanoidArm.RIGHT?1:-1,w=pose.weight();
        stack.translate(sign*(player.getOffhandItem().isEmpty()?-.22:.08)*w,-.08*w,pose.reach()*w);
        stack.mulPose(Axis.YP.rotationDegrees(sign*pose.yaw()*w));
        stack.mulPose(Axis.ZP.rotationDegrees(sign*pose.roll()*w));
        stack.mulPose(Axis.XP.rotationDegrees(pose.pitch()*w));
        ci.cancel();
    }
}
