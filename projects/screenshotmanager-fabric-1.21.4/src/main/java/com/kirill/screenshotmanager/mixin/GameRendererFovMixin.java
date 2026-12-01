package com.kirill.screenshotmanager.mixin;
import com.kirill.screenshotmanager.client.AdvancedCapture;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(GameRenderer.class)
abstract class GameRendererFovMixin {
    @Inject(method="getFov",at=@At("RETURN"),cancellable=true,require=0)
    private void screenshotmanager$panoramaFov(CallbackInfoReturnable<Double> cir){
        if(AdvancedCapture.forcePanoramaFov())cir.setReturnValue(90.0);
    }
}
