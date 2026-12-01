package com.kirill.screenshotmanager.client;

import com.kirill.screenshotmanager.core.ShotFiles;
import com.kirill.screenshotmanager.core.StudioPreferences;
import com.kirill.screenshotmanager.core.DepthMap;
import com.kirill.screenshotmanager.core.FilmLooks;
import com.kirill.screenshotmanager.core.ShotFiles.Shot;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

public final class StudioClient {
    private static KeyMapping edit,library,copy,capture,photo,clean,zoomIn,zoomOut,record,burst,keyframe,directorPlay,directorClear,depthKey,cutoutKey,ghostKey,rollKey,panoKey,superKey,presetKey;
    private static final FilmLooks.Profile[] PHOTO_PRESETS=FilmLooks.profiles(true);
    private static int photoPreset=-1;
    private static boolean depthRequested,depthAttempted;
    private static DepthMap pendingDepth,grabDepth;
    private static final ClipRecorder recorder=new ClipRecorder();
    private static int burstRemaining;
    private static long burstNext;
    private static StudioPreferences preferences;
    private static boolean photoMode,cleanPending,oldHide;
    private static int savedFov;
    private static long cleanStarted;
    private static Shot latest;
    private static StudioTexture preview;
    private static long expires,created,requestId;
    private static volatile long copyUntil;
    private static String toast="";
    private static boolean initialized;
    private StudioClient(){}
    public static void initFabric(){
        keys();
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR,
            Identifier.fromNamespaceAndPath("screenshotmanager","hud"),
            (graphics,delta) -> hud(graphics));
    }
    private static KeyMapping key(String name,int code,KeyMapping.Category category){return new KeyMapping("key.screenshotmanager."+name,InputConstants.Type.KEYSYM,code,category);}
    private static KeyMapping register(String name,int code,KeyMapping.Category category){
        return KeyMappingHelper.registerKeyMapping(key(name,code,category));
    }
    private static void keys(){
        KeyMapping.Category category=KeyMapping.Category.register(Identifier.fromNamespaceAndPath("screenshotmanager","main"));
        edit=register("edit",InputConstants.KEY_O,category);
        library=register("gallery",InputConstants.KEY_P,category);
        copy=register("copy",InputConstants.KEY_K,category);
        capture=register("capture",InputConstants.KEY_F8,category);
        photo=register("photo",InputConstants.KEY_F9,category);
        clean=register("clean",InputConstants.KEY_F10,category);
        zoomIn=register("zoom_in",47,category);
        zoomOut=register("zoom_out",48,category);
        record=register("record",InputConstants.KEY_F6,category);
        burst=register("burst",InputConstants.KEY_F7,category);
        keyframe=register("keyframe",InputConstants.KEY_J,category);
        directorPlay=register("director_play",InputConstants.KEY_L,category);
        directorClear=register("director_clear",InputConstants.KEY_H,category);
        depthKey=register("depth_capture",InputConstants.KEY_F4,category);
        cutoutKey=register("cutout",InputConstants.KEY_U,category);
        ghostKey=register("ghost",InputConstants.KEY_G,category);
        rollKey=register("roll",InputConstants.KEY_R,category);
        panoKey=register("panorama",InputConstants.KEY_I,category);
        superKey=register("super_resolution",InputConstants.KEY_F12,category);
        presetKey=register("photo_preset",InputConstants.KEY_N,category);
    }
    static Path directory(){return Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots");}
    static StudioPreferences preferences(){
        if(preferences==null)preferences=new StudioPreferences(Minecraft.getInstance().gameDirectory.toPath().resolve("config/screenshotmanager.properties"),directory());
        return preferences;
    }
    static void mediaMoved(Path from,Path to,boolean trashed){if(latest!=null&&latest.path().toAbsolutePath().normalize().equals(from.toAbsolutePath().normalize()))latest=trashed?null:new Shot(to,System.currentTimeMillis());}
    static void captureSaved(Path path){latest=new Shot(path,System.currentTimeMillis());notice("Capture saved in Edited");}
    static void notice(String s){toast=s;created=System.currentTimeMillis();expires=created+1000L*preferences().number("hud.seconds",5,2,20);}
    private static void stopPhoto(Minecraft mc){
        if(photoMode){photoMode=false;photoPreset=-1;mc.options.fov().set(savedFov);AdvancedCapture.resetRoll();}
    }
    private static void beginClean(Minecraft mc){
        if(cleanPending||mc.level==null||Minecraft26Compat.screenOpen(mc))return;
        oldHide=Minecraft26Compat.hudHidden(mc);Minecraft26Compat.setHudHidden(mc,true);cleanPending=true;cleanStarted=System.currentTimeMillis();
    }
    private static void restoreClean(Minecraft mc){if(cleanPending){Minecraft26Compat.setHudHidden(mc,oldHide);cleanPending=false;}depthRequested=false;depthAttempted=false;pendingDepth=null;grabDepth=null;}
    public static void afterFrame(){
        Minecraft mc=Minecraft.getInstance();
        if(AdvancedCapture.afterFrame(mc))return;
        if(Director.afterFrame(mc,recorder))return;
        if(recorder.active()){
            if(Minecraft26Compat.screenOpen(mc)||mc.level==null){recorder.finish(false);return;}
            recorder.frame(mc);
            return;
        }
        if(burstRemaining>0&&!Minecraft26Compat.screenOpen(mc)&&mc.level!=null&&System.nanoTime()>=burstNext){
            burstRemaining--;burstNext=System.nanoTime()+350_000_000L;
            Screenshot.grab(mc.gameDirectory,Minecraft26Compat.mainRenderTarget(mc),message->{});
        }
        if(!cleanPending)return;
        if(Minecraft26Compat.screenOpen(mc)||mc.level==null){restoreClean(mc);return;}
        try{
            grabDepth=depthRequested?pendingDepth:null;
            Screenshot.grab(mc.gameDirectory,Minecraft26Compat.mainRenderTarget(mc),message->mc.execute(()->{if(mc.player!=null)mc.player.sendSystemMessage(message);}));
            if(depthRequested&&grabDepth==null)notice("Depth unavailable: normal screenshot saved");
        }catch(Exception ex){notice("Clean capture failed");}
        finally{restoreClean(mc);}
    }
    private static void tick(){
        Minecraft mc=Minecraft.getInstance();
        if(!initialized){
            initialized=true;CompletableFuture.supplyAsync(()->{
                try{return ShotFiles.list(directory()).stream().filter(s->s.path().getParent().equals(directory())).findFirst().orElse(null);}
                catch(Exception e){return null;}
            },ShotFiles.IO).thenAccept(s->mc.execute(()->{if(latest==null)latest=s;}));
        }
        if(preview!=null&&System.currentTimeMillis()>expires){preview.close();preview=null;}
        if(edit==null)return;
        AdvancedCapture.check(mc);
        if(AdvancedCapture.active()){
            while(panoKey.consumeClick()){}while(superKey.consumeClick()){}while(ghostKey.consumeClick()){}while(rollKey.consumeClick()){}while(presetKey.consumeClick()){}
            while(record.consumeClick()){}while(burst.consumeClick()){}while(edit.consumeClick()){}while(library.consumeClick()){}while(copy.consumeClick()){}while(capture.consumeClick()){}while(photo.consumeClick()){}while(clean.consumeClick()){}while(zoomIn.consumeClick()){}while(zoomOut.consumeClick()){}while(depthKey.consumeClick()){}while(cutoutKey.consumeClick()){}while(panoKey.consumeClick()){}while(superKey.consumeClick()){}while(ghostKey.consumeClick()){}while(rollKey.consumeClick()){}while(presetKey.consumeClick()){}while(keyframe.consumeClick()){}while(directorPlay.consumeClick()){}while(directorClear.consumeClick()){}
            return;
        }
        Director.checkWorld(mc,recorder);
        while(directorPlay.consumeClick()){
            if(Director.active())Director.stop(mc,recorder,true);
            else if(!Minecraft26Compat.screenOpen(mc)&&mc.level!=null&&!recorder.active()&&!cleanPending&&burstRemaining==0){
                boolean export=false;
                String result=Director.start(mc,recorder,export);if(result!=null)notice(result);
            }
        }
        while(keyframe.consumeClick()){if(!Director.active()&&!recorder.active()&&!Minecraft26Compat.screenOpen(mc)&&mc.level!=null)notice(Director.add(mc));}
        while(directorClear.consumeClick()){if(!Director.active()&&!Minecraft26Compat.screenOpen(mc)){Director.clear();notice("Flyby start cleared");}}
        if(Director.active()){
            while(record.consumeClick()){}while(burst.consumeClick()){}while(edit.consumeClick()){}while(library.consumeClick()){}while(copy.consumeClick()){}while(capture.consumeClick()){}
            while(photo.consumeClick()){}while(clean.consumeClick()){}while(zoomIn.consumeClick()){}while(zoomOut.consumeClick()){}while(depthKey.consumeClick()){}while(cutoutKey.consumeClick()){}while(panoKey.consumeClick()){}while(superKey.consumeClick()){}while(ghostKey.consumeClick()){}while(rollKey.consumeClick()){}while(presetKey.consumeClick()){}
            return;
        }
        while(record.consumeClick()){
            if(recorder.active())recorder.finish(true);
            else if(!Minecraft26Compat.screenOpen(mc)&&mc.level!=null&&!cleanPending&&burstRemaining==0)recorder.start();
        }
        while(burst.consumeClick()){if(!recorder.active()&&!Minecraft26Compat.screenOpen(mc)&&mc.level!=null&&!cleanPending){burstRemaining=5;burstNext=0;}}
        if(recorder.active()){
            while(edit.consumeClick()){} while(library.consumeClick()){} while(copy.consumeClick()){} while(capture.consumeClick()){}
            while(photo.consumeClick()){} while(clean.consumeClick()){} while(zoomIn.consumeClick()){} while(zoomOut.consumeClick()){}while(depthKey.consumeClick()){}while(cutoutKey.consumeClick()){}while(panoKey.consumeClick()){}while(superKey.consumeClick()){}while(ghostKey.consumeClick()){}while(rollKey.consumeClick()){}while(presetKey.consumeClick()){}
            return;
        }
        if(mc.level==null||Minecraft26Compat.screenOpen(mc))burstRemaining=0;
        if(mc.level==null||Minecraft26Compat.screenOpen(mc))stopPhoto(mc);
        if(cleanPending&&(mc.level==null||Minecraft26Compat.screenOpen(mc)||System.currentTimeMillis()-cleanStarted>3000))restoreClean(mc);
        while(edit.consumeClick()){if(!Minecraft26Compat.screenOpen(mc)){if(latest!=null)Minecraft26Compat.setScreen(mc, new StudioScreen(latest,null));else Minecraft26Compat.setScreen(mc, new LibraryScreen());}}
        while(library.consumeClick()){if(!Minecraft26Compat.screenOpen(mc))Minecraft26Compat.setScreen(mc, new LibraryScreen());}
        while(copy.consumeClick()){if(!Minecraft26Compat.screenOpen(mc)){if(latest!=null)copy(latest);else notice("Take a screenshot with F2 first");}}
        while(photo.consumeClick()){if(!Minecraft26Compat.screenOpen(mc)&&mc.level!=null){
            if(photoMode)stopPhoto(mc);else{savedFov=mc.options.fov().get();photoMode=true;notice("Photo mode enabled");}
        }}
        while(presetKey.consumeClick()){if(photoMode&&!Minecraft26Compat.screenOpen(mc)&&mc.level!=null){int step=false?-1:1;photoPreset=Math.floorMod(photoPreset+step,PHOTO_PRESETS.length);var preset=PHOTO_PRESETS[photoPreset];mc.options.fov().set(preset.fov);notice(preset.title+" | FOV "+preset.fov+" | "+preset.hint);}}
        while(zoomIn.consumeClick()){if(photoMode&&!Minecraft26Compat.screenOpen(mc))mc.options.fov().set(Math.max(30,mc.options.fov().get()-5));}
        while(zoomOut.consumeClick()){if(photoMode&&!Minecraft26Compat.screenOpen(mc))mc.options.fov().set(Math.min(110,mc.options.fov().get()+5));}
        while(ghostKey.consumeClick()){if(!Minecraft26Compat.screenOpen(mc)&&mc.level!=null)AdvancedCapture.toggleGhost(latest);}
        while(rollKey.consumeClick()){if(photoMode&&!Minecraft26Compat.screenOpen(mc))AdvancedCapture.cycleRoll(false);}
        while(panoKey.consumeClick()){if(!Minecraft26Compat.screenOpen(mc)&&mc.level!=null&&!cleanPending&&burstRemaining==0)AdvancedCapture.begin(mc,true);}
        while(superKey.consumeClick()){if(!Minecraft26Compat.screenOpen(mc)&&mc.level!=null&&!cleanPending&&burstRemaining==0&&!AdvancedCapture.active())AdvancedCapture.begin(mc,false);}
        if(AdvancedCapture.active())return;
        while(cutoutKey.consumeClick()){
            if(!Minecraft26Compat.screenOpen(mc)&&mc.level!=null&&!cleanPending&&!recorder.active()&&burstRemaining==0){
                if(mc.crosshairPickEntity instanceof net.minecraft.world.entity.LivingEntity target&&target.isAlive()&&!target.isInvisible()){
                    Minecraft26Compat.setScreen(mc, new EntityCutoutScreen(target));
                }else notice("Aim at a visible living entity");
            }
        }
        while(depthKey.consumeClick()){if(!Minecraft26Compat.screenOpen(mc)&&mc.level!=null&&!cleanPending&&burstRemaining==0){depthRequested=true;depthAttempted=false;pendingDepth=null;beginClean(mc);}}
        while(clean.consumeClick()){if(!Minecraft26Compat.screenOpen(mc)&&mc.level!=null)beginClean(mc);}
        while(capture.consumeClick()){if(!Minecraft26Compat.screenOpen(mc)&&mc.level!=null){
            copyUntil=System.currentTimeMillis()+5000;
            Screenshot.grab(mc.gameDirectory,Minecraft26Compat.mainRenderTarget(mc),message->mc.execute(()->{if(mc.player!=null)mc.player.sendSystemMessage(message);}));
        }}
    }
    private static void copy(Shot shot){
        CompletableFuture.runAsync(()->{
            try{ShotFiles.copyImage(ShotFiles.read(shot.path(),0));}catch(Exception e){throw new RuntimeException(e);}
        },ShotFiles.IO).whenComplete((v,error)->Minecraft.getInstance().execute(()->notice(error==null?"Copied to clipboard":"Clipboard unavailable")));
    }
    private static com.kirill.screenshotmanager.core.WorldCapture.Scene sceneSnapshot(Minecraft mc){
        if(mc.level==null||mc.player==null)return null;
        var cam=Minecraft26Compat.mainCamera(mc);if(!cam.isInitialized())return null;
        var p=cam.position();
        return new com.kirill.screenshotmanager.core.WorldCapture.Scene(mc.level.dimension().toString(),p.x,p.y,p.z,cam.yRot(),cam.xRot(),mc.options.fov().get(),mc.level.getGameTime(),mc.level.isRaining(),mc.level.isThundering(),Minecraft26Compat.hudHidden(mc),System.currentTimeMillis());
    }
    public static void captureLatest(){
        long startedAt=System.currentTimeMillis()-1000L;
        Minecraft mc=Minecraft.getInstance();
        CompletableFuture.supplyAsync(()->{
            for(int attempt=0;attempt<30;attempt++){
                try(var files=Files.list(directory())){
                    Path newest=files.filter(p->p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
                        .filter(p->{try{return Files.getLastModifiedTime(p).toMillis()>=startedAt;}catch(Exception ignored){return false;}})
                        .max(java.util.Comparator.comparingLong(p->{try{return Files.getLastModifiedTime(p).toMillis();}catch(Exception ignored){return 0L;}})).orElse(null);
                    if(newest!=null)return newest;
                }catch(Exception ignored){}
                try{Thread.sleep(100L);}catch(InterruptedException interrupted){Thread.currentThread().interrupt();break;}
            }
            return null;
        },ShotFiles.IO).thenAccept(path->{if(path!=null)mc.execute(()->captured(path));});
    }
    private static void captured(Path path){
        DepthMap capturedDepth=grabDepth;
        boolean auto=System.currentTimeMillis()<copyUntil;
        if(auto)copyUntil=0;
        Minecraft mc=Minecraft.getInstance();
        mc.execute(()->{
            long token=++requestId;
            var scene=sceneSnapshot(mc);
            CompletableFuture.supplyAsync(()->{
                // Vanilla writes asynchronously after this event; only read a complete, stable PNG.
                long last=-1;
                for(int i=0;i<80;i++){
                    try{
                        long size=Files.size(path);
                        if(size>0&&size==last){BufferedImage image=ShotFiles.read(path,384);if(scene!=null)try{com.kirill.screenshotmanager.core.WorldCapture.save(path,scene);}catch(Exception ignored){}if(capturedDepth!=null)try{capturedDepth.save(path);}catch(Exception ignored){}return image;}
                        last=size;
                    }catch(Exception ignored){}
                    try{Thread.sleep(100);}catch(InterruptedException ex){Thread.currentThread().interrupt();break;}
                }
                return null;
            },ShotFiles.IO).whenComplete((image,error)->mc.execute(()->{
                if(image==null||error!=null)return;
                Shot shot=new Shot(path,System.currentTimeMillis());
                if(auto)copy(shot);
                if(token!=requestId)return;
                latest=shot;
                try{
                    StudioTexture next=new StudioTexture(image);
                    if(preview!=null)preview.close();preview=next;
                    notice(auto?"Captured / copying...":capturedDepth!=null?"Depth screenshot saved":"Screenshot saved");
                }catch(Exception ex){notice("Screenshot saved");}
            }));
        });
    }
    private static void hud(GuiGraphicsExtractor g){
        Minecraft mc=Minecraft.getInstance();
        if(Minecraft26Compat.screenOpen(mc)||Minecraft26Compat.hudHidden(mc)||cleanPending||edit==null||recorder.active()||burstRemaining>0||AdvancedCapture.active())return;
        int sw=mc.getWindow().getGuiScaledWidth(),sh=mc.getWindow().getGuiScaledHeight();
        AdvancedCapture.drawGhost(g,sw,sh);
        if(photoMode){
            if(preferences().number("photo.grid",1,0,1)==1){
                for(int i=1;i<=2;i++){
                    StudioUi.box(g,sw*i/3,0,1,sh,0x55ffffff);
                    StudioUi.box(g,0,sh*i/3,sw,1,0x55ffffff);
                }
            }
            String info="PHOTO  |  FOV "+mc.options.fov().get()+"  |  "+zoomIn.getTranslatedKeyMessage().getString()+"/"+zoomOut.getTranslatedKeyMessage().getString()+" Zoom  |  "+clean.getTranslatedKeyMessage().getString()+" Clean shot  |  "+photo.getTranslatedKeyMessage().getString()+" Exit | Roll "+AdvancedCapture.roll()+" deg | "+presetKey.getTranslatedKeyMessage().getString()+" Preset";
            StudioUi.box(g,0,0,sw,14,0xc8182028);
            StudioUi.label(g,mc.font,info,5,3,sw-10,StudioUi.TEXT);
        }
        if(photoMode&&photoPreset>=0){var preset=PHOTO_PRESETS[photoPreset];StudioUi.box(g,0,15,sw,14,0xc8182028);StudioUi.label(g,mc.font,preset.title+" | "+preset.hint,5,18,sw-10,StudioUi.TEXT);}
        if(Director.count()>0){
            String path="FLYBY: start saved | "+keyframe.getTranslatedKeyMessage().getString()+" Set start | "+directorPlay.getTranslatedKeyMessage().getString()+" Play | Shift+Play GIF | "+directorClear.getTranslatedKeyMessage().getString()+" Clear";
            int y=photoMode?29:1;StudioUi.box(g,0,y,sw,14,0xc8182028);StudioUi.label(g,mc.font,path,5,y+3,sw-10,StudioUi.TEXT);
        }
        if(preferences().number("hud.enabled",1,0,1)==0||System.currentTimeMillis()>=expires)return;
        int w=Math.max(1,Math.min(preferences().number("hud.width",168,100,260),sw-12)),imageH=preview==null?0:Math.min(82,Math.max(1,(int)(w*preview.height/(double)preview.width)));
        int h=imageH+30,corner=preferences().number("hud.corner",0,0,3);
        int x=(corner==1||corner==3)?8:sw-w-8,y=corner>=2?18:sh-h-8;
        int slide=(int)(Math.max(0,160-(System.currentTimeMillis()-created))/8);
        y+=slide;
        StudioUi.box(g,x,y,w,h,0xee19212b);
        StudioUi.box(g,x,y,w,2,StudioUi.ACCENT);
        if(preview!=null){
            double scale=Math.min((w-6)/(double)preview.width,(imageH-3)/(double)preview.height);
            int dw=Math.max(1,(int)(preview.width*scale)),dh=Math.max(1,(int)(preview.height*scale));
            preview.draw(g,x+(w-dw)/2,y+3,dw,dh);
        }
        StudioUi.label(g,mc.font,toast,x+5,y+imageH+4,w-10,StudioUi.TEXT);
        String hint=edit.getTranslatedKeyMessage().getString()+" Edit  "+copy.getTranslatedKeyMessage().getString()+" Copy  "+library.getTranslatedKeyMessage().getString()+" Library";
        StudioUi.label(g,mc.font,hint,x+5,y+imageH+16,w-10,StudioUi.MUTED);
        long age=System.currentTimeMillis()-created;
        if(preview!=null&&age<120&&preferences().number("hud.flash",1,0,1)==1){int alpha=(int)(65*(1-age/120.0));g.fill(0,0,sw,sh,(alpha<<24)|0xffffff);}
    }
}
