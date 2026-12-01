package com.kirill.screenshotmanager.mixin;
import com.kirill.screenshotmanager.client.AdvancedCapture;
import net.minecraft.client.Camera;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Camera.class)
abstract class CameraRollMixin {
    @Shadow @Final private Quaternionf rotation;
    @Inject(method="setup",at=@At("TAIL"))
    private void screenshotmanager$roll(CallbackInfo ci){
        int roll=AdvancedCapture.effectiveRoll();
        if(roll!=0)rotation.rotateZ((float)Math.toRadians(roll));
    }
}
