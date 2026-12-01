package com.kirill.screenshotmanager.mixin;

import com.kirill.screenshotmanager.client.StudioClient;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.io.File;
import java.util.function.Consumer;

@Mixin(Screenshot.class)
abstract class ScreenshotCaptureMixin {
    @Inject(method = "grab(Ljava/io/File;Lcom/mojang/blaze3d/pipeline/RenderTarget;Ljava/util/function/Consumer;)V", at = @At("TAIL"))
    private static void screenshotmanager$captureSaved(File gameDirectory, RenderTarget target, Consumer<Component> messageConsumer, CallbackInfo ci) {
        StudioClient.captureLatest();
    }
}
