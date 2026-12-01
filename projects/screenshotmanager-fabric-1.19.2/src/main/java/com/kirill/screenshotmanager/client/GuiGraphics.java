package com.kirill.screenshotmanager.client;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.platform.Window;

/** Small rendering adapter matching the subset of GuiGraphics used by the studio. */
final class GuiGraphics {
    private final PoseStack pose;
    GuiGraphics(PoseStack pose){this.pose=pose;}
    PoseStack pose(){return pose;}
    void fill(int x1,int y1,int x2,int y2,int color){GuiComponent.fill(pose,x1,y1,x2,y2,color);}
    void drawString(Font font,String text,int x,int y,int color,boolean shadow){if(shadow)font.drawShadow(pose,text,x,y,color);else font.draw(pose,text,x,y,color);}
    void drawString(Font font,String text,int x,int y,int color){drawString(font,text,x,y,color,false);}
    void drawCenteredString(Font font,String text,int x,int y,int color){font.drawShadow(pose,text,x-font.width(text)/2f,y,color);}
    void blit(ResourceLocation texture,int x,int y,int w,int h,float u,float v,int texW,int texH,int textureW,int textureH){
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0,texture);
        GuiComponent.blit(pose,x,y,0,u,v,w,h,textureW,textureH);
    }
    void enableScissor(int left,int top,int right,int bottom){
        Window window=Minecraft.getInstance().getWindow();double scale=window.getGuiScale();
        int x=(int)Math.floor(left*scale),y=(int)Math.floor(window.getHeight()-bottom*scale);
        int w=(int)Math.ceil((right-left)*scale),h=(int)Math.ceil((bottom-top)*scale);
        RenderSystem.enableScissor(x,y,w,h);
    }
    void disableScissor(){RenderSystem.disableScissor();}
    void setColor(float r,float g,float b,float a){RenderSystem.setShaderColor(r,g,b,a);}
    void flush(){}
}
