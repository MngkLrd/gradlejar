package com.kirill.screenshotmanager.client;
import com.kirill.screenshotmanager.core.*;
import com.kirill.screenshotmanager.core.CameraTrack.Pose;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import java.awt.image.BufferedImage;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.lwjgl.opengl.GL11;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class AdvancedCapture{
    private static int mode,face,settle,oldW,oldH,roll,oldFov;
    private static long started,ghostEpoch;
    private static boolean oldHide,resized,capturePending;
    private static ClientLevel world;
    private static Pose origin;
    private static final List<BufferedImage> faces=new ArrayList<>();
    private static StudioTexture ghost;
    private AdvancedCapture(){}
    static boolean active(){return mode!=0;}
    public static int roll(){return roll;}
    public static boolean panoramaActive(){return mode==1;}
    static void resetRoll(){roll=0;}
    static void cycleRoll(boolean reverse){roll+=reverse?-5:5;if(roll>45)roll=-45;if(roll<-45)roll=45;StudioClient.notice("Camera roll "+roll+" degrees");}
    static void angles(ViewportEvent.ComputeCameraAngles e){if(mode==1)e.setRoll(0);else if(roll!=0)e.setRoll(e.getRoll()+roll);}
    static void fov(ViewportEvent.ComputeFov e){if(mode==1)e.setFOV(90);}
    static void toggleGhost(ShotFiles.Shot shot){
        long token=++ghostEpoch;
        if(ghost!=null){ghost.close();ghost=null;StudioClient.notice("Ghost shot off");return;}
        if(shot==null){StudioClient.notice("Take a screenshot first");return;}
        CompletableFuture.supplyAsync(()->{try{return ShotFiles.read(shot.path(),1024);}catch(Exception e){return null;}},ShotFiles.IO).thenAccept(img->Minecraft.getInstance().execute(()->{
            if(token!=ghostEpoch||img==null||Minecraft.getInstance().level==null)return;
            ghost=new StudioTexture(fadedGhost(img));StudioClient.notice("Ghost shot on / G off");
        }));
    }
    private static BufferedImage fadedGhost(BufferedImage source){
        BufferedImage out=new BufferedImage(source.getWidth(),source.getHeight(),BufferedImage.TYPE_INT_ARGB);
        int[] row=new int[source.getWidth()];
        for(int y=0;y<source.getHeight();y++){source.getRGB(0,y,row.length,1,row,0,row.length);for(int x=0;x<row.length;x++)row[x]=(row[x]&0x00ffffff)|0x55000000;out.setRGB(0,y,row.length,1,row,0,row.length);}
        return out;
    }
    static void drawGhost(GuiGraphicsExtractor g,int w,int h){
        if(ghost==null||active())return;
        double k=Math.min(w/(double)ghost.width,h/(double)ghost.height);int dw=(int)(ghost.width*k),dh=(int)(ghost.height*k);
        ghost.draw(g,(w-dw)/2,(h-dh)/2,dw,dh);
    }
    static void begin(Minecraft mc,boolean panorama){
        if(active()||mc.level==null||mc.player==null||Minecraft26Compat.screenOpen(mc))return;
        if(!panorama&&ModList.get().isLoaded("iris")){StudioClient.notice("2x capture unavailable while Iris is installed");return;}
        var cam=Minecraft26Compat.mainCamera(mc);if(!cam.isInitialized())return;
        if(panorama&&mc.getWindow().getWidth()<mc.getWindow().getHeight()){StudioClient.notice("Panorama requires a landscape viewport");return;}
        var v=cam.position();origin=new Pose(v.x,v.y,v.z,cam.yRot(),cam.xRot());
        world=mc.level;oldHide=Minecraft26Compat.hudHidden(mc);Minecraft26Compat.setHudHidden(mc,true);
        if(panorama){oldFov=mc.options.fov().get();mc.options.fov().set(90);}
        mode=panorama?1:2;face=settle=0;faces.clear();started=System.nanoTime();
    }
    public static Pose panoramaPose(){return mode==1&&origin!=null?new Pose(origin.x(),origin.y(),origin.z(),Panorama.YAW[face],Panorama.PITCH[face]):null;}
    public static void beforeFrame(RenderFrameEvent.Pre event){
        if(mode!=2||resized)return;Minecraft mc=Minecraft.getInstance();var target=mc.getMainRenderTarget();
        oldW=target.width;oldH=target.height;int max=GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
        if(oldW*2>max||oldH*2>max||(long)oldW*oldH*4>16_000_000L){finish(mc);StudioClient.notice("2x capture exceeds 16 MP / GPU limit");return;}
        try{
            resized=true;target.resize(oldW*2,oldH*2);
            mc.gameRenderer.resize(oldW*2,oldH*2);
        }catch(RuntimeException e2){finish(mc);StudioClient.notice("2x framebuffer unavailable");}
    }
    private static BufferedImage read(NativeImage image,boolean square){
        int w=image.getWidth(),h=image.getHeight(),side=Math.min(w,h),outW=square?Math.min(side,1024):w,outH=square?outW:h;
        var out=new BufferedImage(outW,outH,BufferedImage.TYPE_INT_RGB);int[] row=new int[outW];
        for(int y=0;y<outH;y++){
            for(int x=0;x<outW;x++){
                int ix=square?(w-side)/2+x*side/outW:x,iy=square?(h-side)/2+y*side/outH:y;
                int c=image.getPixel(ix,iy);row[x]=0xff000000|(c&0x00ffffff);
            }out.setRGB(0,y,outW,1,row,0,outW);
        }return out;
    }
    static boolean afterFrame(Minecraft mc){
        if(!active())return false;
        if(mc.level!=world||Minecraft26Compat.screenOpen(mc)){finish(mc);return true;}
        if(capturePending)return true;
        if(mode==2&&!resized){finish(mc);return true;}
        if(mode==1&&++settle<3)return true;
        if(mode==1)settle=0;
        capturePending=true;
        try{
            Screenshot.takeScreenshot(mc.getMainRenderTarget(),image->mc.execute(()->{
                try{
                    if(mode==2){var output=read(image,false);finish(mc);save(mc,output,null);}
                    else if(mode==1){faces.add(read(image,true));face++;if(face>=6){var copy=List.copyOf(faces);finish(mc);save(mc,null,copy);}}
                }catch(RuntimeException|LinkageError ex){finish(mc);StudioClient.notice("Advanced capture failed");}
                finally{image.close();capturePending=false;}
            }));
        }catch(RuntimeException|LinkageError ex){capturePending=false;finish(mc);StudioClient.notice("Advanced capture failed");}
        return true;
    }
    static void check(Minecraft mc){
        if(mc.level==null&&ghost!=null){ghost.close();ghost=null;ghostEpoch++;}
        if(active()&&(mc.level!=world||Minecraft26Compat.screenOpen(mc)||System.nanoTime()-started>12_000_000_000L))finish(mc);
    }
    private static void finish(Minecraft mc){
        if(mode==0)return;
        try{
            if(resized){mc.getMainRenderTarget().resize(oldW,oldH);mc.gameRenderer.resize(oldW,oldH);}
        }finally{if(mode==1)mc.options.fov().set(oldFov);resized=false;capturePending=false;mode=0;face=0;faces.clear();world=null;origin=null;Minecraft26Compat.setHudHidden(mc,oldHide);}
    }
    private static void save(Minecraft mc,BufferedImage image,List<BufferedImage> cube){
        CompletableFuture.supplyAsync(()->{
            try{
                var output=cube==null?image:Panorama.stitch(cube,Math.min(4096,cube.getFirst().getWidth()*4));
                return CreatorExport.save(StudioClient.directory().resolve("edited"),output,false,100,0,0);
            }catch(Exception e){throw new RuntimeException(e);}
        },ShotFiles.IO).whenComplete((p,e)->mc.execute(()->{if(e==null)StudioClient.captureSaved(p);else StudioClient.notice("Capture export failed");}));
    }
}
