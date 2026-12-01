package com.kirill.screenshotmanager.client;
import com.kirill.screenshotmanager.core.DepthMap;
import net.minecraft.client.Minecraft;
/**
 * Minecraft 26.2 moved rendering to GPU render-state textures. The old GL depth attachment
 * is not a supported readback surface. Return null rather than reading unrelated GPU memory.
 */
final class DepthCapture {
    private DepthCapture(){}
    static DepthMap read(Minecraft mc){return null;}
}
