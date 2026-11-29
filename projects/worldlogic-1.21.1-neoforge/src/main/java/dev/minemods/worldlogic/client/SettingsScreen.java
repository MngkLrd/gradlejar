package dev.minemods.worldlogic.client;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
/** The sole player-facing configuration: one shared Superrealism baseline. */
public final class SettingsScreen extends Screen{
 private final Screen parent;
 public SettingsScreen(Screen parent){super(Component.literal("World Logic: Superrealism"));this.parent=parent;}
 private boolean remote(){return minecraft!=null&&minecraft.level!=null&&minecraft.getSingleplayerServer()==null;}
 @Override protected void init(){
  int w=Math.min(width-20,360),left=(width-w)/2;
  addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(left,height-30,w,20).build());
 }
 @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
  super.render(g,mouseX,mouseY,partial);
  g.drawCenteredString(font,title,width/2,12,0xffffff);
  if(remote()){
   g.drawCenteredString(font,"Superrealism is controlled by the server.",width/2,42,0xc0c0c0);
   return;
  }
  g.drawCenteredString(font,"One profile: SUPERREALISM",width/2,38,0xc0e0c0);
  g.drawCenteredString(font,"All implemented Core mechanics are enabled by default.",width/2,58,0xbfbfbf);
  g.drawCenteredString(font,"Modeled weather and movement inertia are enabled.",width/2,74,0xbfbfbf);
  g.drawCenteredString(font,"Downhill-slope knockdowns are disabled.",width/2,90,0xbfbfbf);
  g.drawCenteredString(font,"Failed-jump stumbling, collisions and landing physics remain enabled.",width/2,106,0xbfbfbf);
  g.drawCenteredString(font,"Addon-owned mechanics remain controlled by their providers.",width/2,122,0xbfbfbf);
 }
 @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
