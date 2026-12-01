package com.kirill.screenshotmanager.client;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
public final class StudioTexture implements AutoCloseable {
    private static final AtomicInteger IDS=new AtomicInteger();
    private final Identifier id;
    private final DynamicTexture texture;
    private final int width,height;
    public StudioTexture(BufferedImage image){
        width=image.getWidth();height=image.getHeight();
        NativeImage nativeImage=new NativeImage(width,height,false);
        for(int y=0;y<height;y++)for(int x=0;x<width;x++){
            int p=image.getRGB(x,y);
            nativeImage.setPixelRGBA(x,y,((p>>>24)&255)<<24|((p>>>16)&255)|((p>>>8)&255)<<8|(p&255)<<16);
        }
        texture=new DynamicTexture(()->"Screenshot Manager Studio",nativeImage);
        id=Identifier.fromNamespaceAndPath("screenshotmanager","studio_"+IDS.incrementAndGet());
        Minecraft.getInstance().getTextureManager().register(id,texture);
    }
    public void draw(GuiGraphicsExtractor g,int x,int y,int w,int h){
        g.blit(RenderPipelines.GUI_TEXTURED,id,x,y,0f,0f,w,h,width,height);
    }
    public void drawTinted(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){
        g.blit(RenderPipelines.GUI_TEXTURED,id,x,y,0f,0f,w,h,width,height,color);
    }
    @Override public void close(){Minecraft.getInstance().getTextureManager().release(id);}
}
