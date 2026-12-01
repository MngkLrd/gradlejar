package com.kirill.screenshotmanager.mixin;
import com.kirill.screenshotmanager.client.AdvancedCapture;
import com.kirill.screenshotmanager.client.StudioClient;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(GameRenderer.class)
abstract class GameRendererCaptureMixin {
    @Inject(method="render",at=@At("HEAD"))
    private void screenshotmanager$beforeFrame(CallbackInfo ci){AdvancedCapture.beforeFrame();}
    @Inject(method="render",at=@At("TAIL"))
    private void screenshotmanager$afterFrame(CallbackInfo ci){StudioClient.afterFrame();}
}
