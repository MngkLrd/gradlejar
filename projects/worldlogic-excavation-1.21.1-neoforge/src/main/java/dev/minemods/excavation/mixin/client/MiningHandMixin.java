package dev.minemods.excavation.mixin.client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.minemods.worldlogic.api.WorldLogicAnimations;
import dev.minemods.worldlogic.api.client.WorldLogicAnimationClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class MiningHandMixin {
    @Shadow protected abstract void renderPlayerArm(PoseStack stack,MultiBufferSource buffers,int light,float equip,float swing,HumanoidArm arm);

    /** Core animates logical hand tracks. This adapter only draws an otherwise hidden empty support arm for Excavation clips. */
    @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true)
    private void worldlogic$supportHand(AbstractClientPlayer player,float partial,float pitch,InteractionHand hand,float swing,ItemStack item,float equip,PoseStack stack,MultiBufferSource buffers,int light,CallbackInfo ci){
        if(player.isInvisible()||player.isUsingItem()||!player.getOffhandItem().isEmpty())return;
        if(WorldLogicAnimationClient.sample(player,"mining_support",partial).isEmpty())return;
        var support=WorldLogicAnimationClient.sample(player,"off_hand",partial);
        if(support.isEmpty())return;
        if(hand==InteractionHand.OFF_HAND){ci.cancel();return;}
        HumanoidArm off=player.getMainArm().getOpposite();
        float sign=player.getMainArm()==HumanoidArm.RIGHT?1f:-1f;
        stack.pushPose();
        worldlogic$apply(stack,support.get());
        stack.translate(sign*.56f,-.12f,-.05f);
        renderPlayerArm(stack,buffers,light,equip,0,off);
        stack.popPose();
    }

    /** Apply Core's main_hand/off_hand additive pose to the actual first-person arm and held item. */
    @Inject(method="renderArmWithItem",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",ordinal=0,shift=At.Shift.AFTER))
    private void worldlogic$applyHand(AbstractClientPlayer player,float partial,float pitch,InteractionHand hand,float swing,ItemStack item,float equip,PoseStack stack,MultiBufferSource buffers,int light,CallbackInfo ci){
        if(player.isInvisible()||player.isUsingItem())return;
        String bone=hand==InteractionHand.MAIN_HAND?"main_hand":"off_hand";
        WorldLogicAnimationClient.sample(player,bone,partial).ifPresent(p->worldlogic$apply(stack,p));
    }

    @Unique
    private static void worldlogic$apply(PoseStack stack,WorldLogicAnimations.Pose pose){
        stack.translate(pose.x()/16f,pose.y()/16f,pose.z()/16f);
        stack.mulPose(Axis.XP.rotation(pose.rx()));
        stack.mulPose(Axis.YP.rotation(pose.ry()));
        stack.mulPose(Axis.ZP.rotation(pose.rz()));
        stack.scale(1f+pose.sx(),1f+pose.sy(),1f+pose.sz());
    }
}
