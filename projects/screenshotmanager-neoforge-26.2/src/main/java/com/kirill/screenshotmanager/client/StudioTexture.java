package com.kirill.screenshotmanager.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;

/** Render-thread only; never stores a full-size source image on the GPU. */
final class StudioTexture implements AutoCloseable {
    private static final AtomicInteger ID=new AtomicInteger();
    final Identifier id;
    final int width,height;
    private boolean closed;
    StudioTexture(BufferedImage img){
        width=img.getWidth();height=img.getHeight();
        NativeImage n=new NativeImage(width,height,false);
        boolean owned=false;
        try{
            int[] row=new int[width];
            for(int y=0;y<height;y++){
                img.getRGB(0,y,width,1,row,0,width);
                for(int x=0;x<width;x++)n.setPixel(x,y,row[x]);
            }
            id=Identifier.fromNamespaceAndPath("screenshotmanager","dynamic/studio_"+ID.incrementAndGet());
            DynamicTexture t=new DynamicTexture(()->"Screenshot Manager preview",n);owned=true;
            Minecraft.getInstance().getTextureManager().register(id,t);
        }finally{if(!owned)n.close();}
    }
    void draw(GuiGraphicsExtractor g,int x,int y,int w,int h){if(!closed&&w>0&&h>0)g.blit(id,x,y,x+w,y+h,0f,1f,0f,1f);}
    public void close(){if(!closed){closed=true;Minecraft.getInstance().getTextureManager().release(id);}}
}
