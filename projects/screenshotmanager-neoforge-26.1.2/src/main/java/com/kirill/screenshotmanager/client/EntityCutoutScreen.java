package com.kirill.screenshotmanager.client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
public final class EntityCutoutScreen extends StudioBaseScreen {
    private final LivingEntity target;
    public EntityCutoutScreen(LivingEntity target){super(Component.literal("Entity Cutout"));this.target=target;}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        super.extractRenderState(g,mx,my,dt);
        int w=Math.min(430,width-32),x=(width-w)/2,y=height/2-34;
        StudioUi.box(g,x,y,w,68,0xee19212b);
        StudioUi.label(g,font,"ENTITY CUTOUT",x+12,y+10,w-24,StudioUi.TEXT);
        StudioUi.label(g,font,"Not available in the 26.x extracted GUI renderer",x+12,y+29,w-24,StudioUi.MUTED);
        StudioUi.label(g,font,target==null?"No target":"Target: "+target.getName().getString(),x+12,y+45,w-24,StudioUi.MUTED);
    }
    @Override public boolean keyPressed(KeyEvent event){if(event.isEscape()){onClose();return true;}return super.keyPressed(event);}
    @Override public void onClose(){Minecraft.getInstance().gui.setScreen(null);}
}
