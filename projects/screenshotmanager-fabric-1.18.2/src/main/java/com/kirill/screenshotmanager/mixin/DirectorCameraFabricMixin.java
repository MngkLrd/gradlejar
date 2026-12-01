package com.kirill.screenshotmanager.mixin;

import com.kirill.screenshotmanager.client.AdvancedCapture;
import com.kirill.screenshotmanager.client.Director;
import net.minecraft.client.Camera;
import com.mojang.math.Quaternion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class DirectorCameraFabricMixin {
    @Shadow protected abstract void setPosition(double x,double y,double z);
    @Shadow protected abstract void setRotation(float yaw,float pitch);
    @Shadow private boolean detached;
    @Shadow @Final private Quaternion rotation;
    @Inject(method="setup",at=@At("RETURN"))
    private void screenshotmanager$director(BlockGetter level,Entity entity,boolean thirdPerson,boolean inverse,float partialTick,CallbackInfo ci){
        var capture=AdvancedCapture.panoramaPose();
        if(capture!=null){setPosition(capture.x(),capture.y(),capture.z());setRotation(capture.yaw(),capture.pitch());detached=false;}
        else{var pose=Director.currentPose();if(pose!=null){setPosition(pose.x(),pose.y(),pose.z());setRotation(pose.yaw(),pose.pitch());detached=true;}}
        if(!AdvancedCapture.panoramaActive()&&AdvancedCapture.roll()!=0){float half=(float)Math.toRadians(AdvancedCapture.roll())*0.5F;rotation.mul(new Quaternion(0.0F,0.0F,(float)Math.sin(half),(float)Math.cos(half)));}
    }
}
