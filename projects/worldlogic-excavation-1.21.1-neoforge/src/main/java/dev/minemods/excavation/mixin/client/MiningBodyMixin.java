package dev.minemods.excavation.mixin.client;
import dev.minemods.excavation.MiningAnimationClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(HumanoidModel.class)
public abstract class MiningBodyMixin{
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart body;
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void excavation$miningPose(LivingEntity entity,float limbSwing,float limbAmount,float age,float yaw,float pitch,CallbackInfo ci){
        if(!(entity instanceof Player player))return;
        var p=MiningAnimationClient.pose(player);if(p==null)return;
        boolean right=player.getMainArm()==HumanoidArm.RIGHT;float sign=right?1:-1,w=p.weight();
        ModelPart main=right?rightArm:leftArm,off=right?leftArm:rightArm;
        float rad=(float)Math.PI/180;
        main.xRot=main.xRot*(1-w)+p.pitch()*rad*w;
        main.yRot=main.yRot*(1-w)+sign*p.yaw()*rad*w;
        main.zRot=main.zRot*(1-w)+sign*p.roll()*rad*w;
        body.yRot+=sign*p.yaw()*rad*.25f*w;
        if(player.getOffhandItem().isEmpty()){
            var grip=dev.minemods.excavation.MiningMotion.support(p);
            main.yRot+=sign*.28f*w;
            off.xRot=off.xRot*(1-w)+grip.pitch()*rad*w;
            off.yRot=off.yRot*(1-w)-sign*grip.yaw()*rad*w;
            off.zRot=off.zRot*(1-w)-sign*grip.roll()*rad*w;
        }
    }
}
