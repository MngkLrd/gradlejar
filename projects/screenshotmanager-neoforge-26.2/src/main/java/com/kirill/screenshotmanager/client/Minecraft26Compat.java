package com.kirill.screenshotmanager.client;
import net.minecraft.client.Minecraft;
/** Small client API adapter for Minecraft 26.2+. */
final class Minecraft26Compat {
    private Minecraft26Compat(){}
    static void setHudHidden(Minecraft mc,boolean hidden){if(mc.gui.hud.isHidden()!=hidden)mc.gui.hud.toggle();}
}
