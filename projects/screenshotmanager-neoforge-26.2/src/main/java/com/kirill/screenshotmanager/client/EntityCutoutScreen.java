package com.kirill.screenshotmanager.client;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
/** Placeholder until entity isolation is rebuilt on the 26.x render-state pipeline. */
final class EntityCutoutScreen extends StudioBaseScreen {
    EntityCutoutScreen(LivingEntity subject){super(Component.literal("Entity Cutout"));}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        StudioUi.box(g,0,0,width,height,StudioUi.BG);
        g.centeredText(font,"ENTITY CUTOUT",width/2,height/2-18,StudioUi.ACCENT);
        g.centeredText(font,"Portrait isolation is not yet available on Minecraft 26.2+",width/2,height/2+2,StudioUi.TEXT);
        g.centeredText(font,"The legacy depth-mask renderer is no longer supported",width/2,height/2+18,StudioUi.MUTED);
        g.centeredText(font,"Press Escape to return",width/2,height/2+36,StudioUi.MUTED);
    }
}
