package com.kirill.screenshotmanager.mixin;
import com.kirill.screenshotmanager.client.StudioClient;
import net.minecraft.client.Screenshot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Screenshot.class)
abstract class ScreenshotHookMixin {
    @Inject(method="grab",at=@At("HEAD"),require=0)
    private static void screenshotmanager$capture(CallbackInfo ci){StudioClient.captureRequested();}
}
