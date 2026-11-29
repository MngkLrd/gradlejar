package dev.minemods.excavation.mixin.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.minemods.excavation.MiningAnimationClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemInHandRenderer.class)
public abstract class MiningHandMixin{
    @Inject(method="applyItemArmAttackTransform",at=@At("HEAD"),cancellable=true)
    private void excavation$miningArc(PoseStack stack,HumanoidArm arm,float swing,CallbackInfo ci){
        var player=Minecraft.getInstance().player;
        if(player==null||arm!=player.getMainArm())return;
        var pose=MiningAnimationClient.pose(player);if(pose==null)return;
        float sign=arm==HumanoidArm.RIGHT?1:-1,w=pose.weight();
        stack.translate(sign*.08*w,-.08*w,pose.reach()*w);
        stack.mulPose(Axis.YP.rotationDegrees(sign*pose.yaw()*w));
        stack.mulPose(Axis.ZP.rotationDegrees(sign*pose.roll()*w));
        stack.mulPose(Axis.XP.rotationDegrees(pose.pitch()*w));
        ci.cancel();
    }
}
