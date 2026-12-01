package com.kirill.screenshotmanager.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
/** Small client API adapter for Minecraft 26.2+. */
final class Minecraft26Compat {
    private Minecraft26Compat(){}
    static void setHudHidden(Minecraft mc,boolean hidden){if(mc.gui.hud.isHidden()!=hidden)mc.gui.hud.toggle();}
    static int mouseButton(MouseButtonEvent event){if(event.isLeft())return 0;if(event.isRight())return 1;return event.button()==2?2:-1;}
}
