package com.kirill.screenshotmanager.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderTarget;
import net.minecraft.client.input.MouseButtonEvent;
/** Minecraft 26.1.2 client API adapter. The screen/HUD/framebuffer accessors moved in 26.2. */
final class Minecraft26Compat {
    private Minecraft26Compat(){}
    static boolean screenOpen(Minecraft mc){return mc.screen!=null;}
    static void setScreen(Minecraft mc,Screen screen){mc.setScreen(screen);}
    static RenderTarget mainRenderTarget(Minecraft mc){return mc.getMainRenderTarget();}
    static Camera mainCamera(Minecraft mc){return mc.gameRenderer.getMainCamera();}
    static boolean hudHidden(Minecraft mc){return mc.options.hideGui;}
    static void setHudHidden(Minecraft mc,boolean hidden){mc.options.hideGui=hidden;}
    static int mouseButton(MouseButtonEvent event){if(event.isLeft())return 0;if(event.isRight())return 1;return event.button()==2?2:-1;}
}
