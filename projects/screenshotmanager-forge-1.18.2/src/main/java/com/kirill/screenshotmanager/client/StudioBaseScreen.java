package com.kirill.screenshotmanager.client;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Compatibility bridge for pre-1.19.3 PoseStack-based screens. */
abstract class StudioBaseScreen extends Screen {
    protected StudioBaseScreen(Component title){super(title);}
    public void render(GuiGraphics g,int mouseX,int mouseY,float partialTick){}
    @Override public final void render(PoseStack pose,int mouseX,int mouseY,float partialTick){
        render(new GuiGraphics(pose),mouseX,mouseY,partialTick);
    }
    @Override public final void renderBackground(PoseStack pose){}
}
