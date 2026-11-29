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
            main.yRot+=sign*.28f*w;
            // Aim support arm at a point on the moving primary grip, in model coordinates.
            // Approximate handle anchor (vanilla item display transforms vary by resource pack).
            var target=new org.joml.Vector3f(-sign*1.1f,8.5f,-2.0f);
            new org.joml.Matrix3f().rotationZYX(main.zRot,main.yRot,main.xRot).transform(target);
            target.add(main.x-off.x,main.y-off.y,main.z-off.z);
            float len=target.length();
            if(len>.001f){
                float gripPitch=(float)Math.asin(Math.max(-1,Math.min(1,target.z/len)));
                float roll=(float)Math.atan2(-target.x,target.y);
                off.xRot=off.xRot*(1-w)+gripPitch*w;
                off.yRot=off.yRot*(1-w);
                off.zRot=off.zRot*(1-w)+roll*w;
            }
        }
    }
}
