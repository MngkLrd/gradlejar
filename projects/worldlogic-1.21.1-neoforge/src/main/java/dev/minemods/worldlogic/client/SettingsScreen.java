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
 private int line(GuiGraphics g,String value,int y,int color){
  int maxWidth=Math.max(80,width-24);
  for(var wrapped:font.split(Component.literal(value),maxWidth)){g.drawCenteredString(font,wrapped,width/2,y,color);y+=12;}
  return y+3;
 }
 @Override protected void init(){
  int w=Math.max(12,Math.min(width-20,360)),left=(width-w)/2;
  addRenderableWidget(Button.builder(Component.translatable("gui.back"),b->onClose()).bounds(left,height-30,w,20).build());
 }
 @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial){
  super.render(g,mouseX,mouseY,partial);
  g.drawCenteredString(font,title,width/2,12,0xffffff);
  if(remote()){
   line(g,"Superrealism is controlled by the server.",42,0xc0c0c0);
   return;
  }
  int y=38;
  y=line(g,"One profile: SUPERREALISM",y,0xc0e0c0);
  y=line(g,"All implemented Core mechanics are enabled by default.",y,0xbfbfbf);
  y=line(g,"Modeled weather and movement inertia are enabled.",y,0xbfbfbf);
  y=line(g,"Downhill and narrow-edge knockdowns, plus prone roll-down, are disabled. Ice/rain slipping and failed-jump stumbling remain enabled.",y,0xbfbfbf);
  y=line(g,"Failed-jump stumbling, natural gravity, collisions and landing physics remain enabled.",y,0xbfbfbf);
  line(g,"Addon-owned mechanics remain controlled by their providers.",y,0xbfbfbf);
 }
 @Override public void onClose(){if(minecraft!=null)minecraft.setScreen(parent);}
}
