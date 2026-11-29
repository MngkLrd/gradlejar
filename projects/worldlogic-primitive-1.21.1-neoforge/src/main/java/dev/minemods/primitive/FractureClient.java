package dev.minemods.primitive;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

@EventBusSubscriber(modid=Primitive.ID,value=Dist.CLIENT)
public final class FractureClient {
    @SubscribeEvent public static void open(PlayerInteractEvent.RightClickItem e){
        if(!e.getLevel().isClientSide||e.getEntity().isCreative()||e.getEntity().isSpectator()||e.getHand()!=InteractionHand.MAIN_HAND||!e.getEntity().isShiftKeyDown()||!FractureApi.held(e.getEntity().getMainHandItem(),e.getEntity().getOffhandItem()))return;
        var mc=Minecraft.getInstance();if(mc.screen!=null)return;
        mc.setScreen(new WorkScreen());e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
    }
    static void feedback(FractureNetwork.Feedback message){
        if(Minecraft.getInstance().screen instanceof WorkScreen screen)screen.accept(message);
    }
    private record P(double x,double y,double z,FractureGeometry.V original){}
    private record Polygon(int face,List<P> points,double depth,int color){}
    private record Target(int face,FractureGeometry.V point){}
    private static final class WorkScreen extends Screen{
        private double yaw=.65,pitch=.36;private int angle=42,azimuth=0,revision=-1;private FractureGeometry.ToolKind kind=FractureGeometry.ToolKind.PICKAXE;
        private long pressed=-1;private boolean rotating=false;private Target locked;private List<FractureGeometry.Segment> crackLines=List.of();
        private long waitingUntil=-1,statusUntil=-1;
        private int expectedRevision=-1;
        private Component status=Component.empty();
        private FractureGeometry.Shape cachedShape;private FractureGeometry.Mesh cachedMesh;
        private int left,top,panelWidth,panelHeight,workLeft,workTop,workWidth,workHeight;
        private net.minecraft.client.gui.components.Button roleButton,assembleButton;
        @Override protected void init(){
            panelWidth=Math.min(292,width-12);panelHeight=Math.min(218,height-12);
            left=(width-panelWidth)/2;top=(height-panelHeight)/2;
            workLeft=left+9;workTop=top+30;workWidth=panelWidth-18;workHeight=Math.max(24,panelHeight-98);
            int half=(panelWidth-24)/2,by=top+panelHeight-49;
            roleButton=addRenderableWidget(net.minecraft.client.gui.components.Button.builder(tr("kind."+kind.id()),button->{
                if(pressed>=0||awaiting())return;
                var all=FractureGeometry.ToolKind.values();kind=all[(kind.ordinal()+1)%all.length];button.setMessage(tr("kind."+kind.id()));
            }).bounds(left+9,by,half,20).build());
            assembleButton=addRenderableWidget(net.minecraft.client.gui.components.Button.builder(tr("assemble"),button->{
                var s=shape();if(s==null||pressed>=0||awaiting())return;
                waitingUntil=System.nanoTime()+1_500_000_000L;send(2,s.revision(),kind.ordinal(),new FractureGeometry.V(0,0,0),0);
            }).bounds(left+15+half,by,panelWidth-24-half,20).build());
        }
        WorkScreen(){super(Component.translatable("worldlogicprimitive.fracture.title"));}
        public boolean isPauseScreen(){return false;}
        private boolean awaiting(){
            if(waitingUntil>=System.nanoTime())return true;
            var current=shape();
            return expectedRevision>=0&&current!=null&&current.revision()<expectedRevision&&System.nanoTime()<statusUntil;
        }
        private void accept(FractureNetwork.Feedback message){
            var results=FractureApi.Outcome.values();
            if(message.outcome()<0||message.outcome()>=results.length)return;
            var result=results[message.outcome()];
            if(message.op()==0&&result==FractureApi.Outcome.STARTED)return;
            if(message.op()==0){pressed=-1;locked=null;}
            waitingUntil=-1;expectedRevision=message.revision();
            status=tr(result.name().toLowerCase(Locale.ROOT));statusUntil=System.nanoTime()+2_000_000_000L;
        }
        private static Component tr(String key,Object... values){return Component.translatable("worldlogicprimitive.fracture."+key,values);}
        private void send(int op,int rev,int face,FractureGeometry.V v,int a){
            PacketDistributor.sendToServer(new FractureNetwork.Action(op,rev,face,(int)Math.round(v.x()*4096),(int)Math.round(v.y()*4096),(int)Math.round(v.z()*4096),a,azimuth));
        }
        private void simple(int op,int rev){send(op,rev,0,new FractureGeometry.V(0,0,0),0);}
        private FractureGeometry.Shape shape(){
            if(minecraft==null||minecraft.player==null)return null;
            return FractureData.read(minecraft.player.getMainHandItem()).orElse(null);
        }
        private void refresh(FractureGeometry.Shape shape){if(!shape.equals(cachedShape)){cachedShape=shape;cachedMesh=FractureGeometry.mesh(shape);crackLines=FractureGeometry.crackSegments(shape);}}
        @Override public void tick(){
            if(minecraft==null||minecraft.player==null||!FractureApi.held(minecraft.player.getMainHandItem(),minecraft.player.getOffhandItem()))onClose();
        }
        private P project(FractureGeometry.V v){
            double x=Math.cos(yaw)*v.x()+Math.sin(yaw)*v.z(),z=-Math.sin(yaw)*v.x()+Math.cos(yaw)*v.z();
            double y=Math.cos(pitch)*v.y()-Math.sin(pitch)*z;z=Math.sin(pitch)*v.y()+Math.cos(pitch)*z;
            double scale=Math.min(workWidth*.40,workHeight*.52);return new P(workLeft+workWidth*.5+x*scale,workTop+workHeight*.5-y*scale,z,v);
        }
        private List<Polygon> polygons(FractureGeometry.Shape shape){
            refresh(shape);var out=new ArrayList<Polygon>();
            for(var f:cachedMesh.faces()){
                List<P> points=f.vertices().stream().map(this::project).toList();
                P a=points.get(0),b=points.get(1),c=points.get(2);
                // Projection has screen Y reversed; outward faces toward camera have negative area.
                double cross=(b.x-a.x)*(c.y-a.y)-(b.y-a.y)*(c.x-a.x);if(cross>=-1e-6)continue;
                double depth=points.stream().mapToDouble(P::z).average().orElse(0);
                double l=.58+.35*Math.max(0,f.normal().dot(new FractureGeometry.V(-.4,.75,.5).unit()));
                int r=(int)((f.plane()>=14?170:142)*l),g=(int)((f.plane()>=14?167:141)*l),bl=(int)((f.plane()>=14?151:132)*l);
                out.add(new Polygon(f.plane(),points,depth,0xff000000|r<<16|g<<8|bl));
            }
            out.sort(Comparator.comparingDouble(Polygon::depth));return out;
        }
        private Target target(List<Polygon> polygons,double x,double y){
            for(int k=polygons.size()-1;k>=0;k--){var p=polygons.get(k);P a=p.points.getFirst();
                for(int i=1;i+1<p.points.size();i++){P b=p.points.get(i),c=p.points.get(i+1);
                    double d=(b.y-c.y)*(a.x-c.x)+(c.x-b.x)*(a.y-c.y);if(Math.abs(d)<1e-8)continue;
                    double u=((b.y-c.y)*(x-c.x)+(c.x-b.x)*(y-c.y))/d,v=((c.y-a.y)*(x-c.x)+(a.x-c.x)*(y-c.y))/d,w=1-u-v;
                    if(u>=0&&v>=0&&w>=0)return new Target(p.face,a.original.mul(u).add(b.original.mul(v)).add(c.original.mul(w)));
                }
            }return null;
        }
        private void fill(GuiGraphics g,Polygon p,int color){
            var v=p.points;int min=(int)Math.floor(v.stream().mapToDouble(P::y).min().orElse(0)),max=(int)Math.ceil(v.stream().mapToDouble(P::y).max().orElse(0));
            for(int y=Math.max(0,min);y<=Math.min(height-1,max);y++){
                double left=Double.POSITIVE_INFINITY,right=Double.NEGATIVE_INFINITY;
                for(int i=0;i<v.size();i++){P a=v.get(i),b=v.get((i+1)%v.size());double scan=y+.5;
                    if((a.y<=scan&&b.y>scan)||(b.y<=scan&&a.y>scan)){double x=a.x+(b.x-a.x)*(scan-a.y)/(b.y-a.y);left=Math.min(left,x);right=Math.max(right,x);}
                }
                if(left<right)g.fill(Math.max(0,(int)Math.floor(left)),y,Math.min(width,(int)Math.ceil(right)),y+1,color);
            }
        }
        private void bevel(GuiGraphics g,int x,int y,int w,int h,boolean raised){
            g.fill(x,y,x+w,y+h,0xff000000);g.fill(x+1,y+1,x+w-1,y+h-1,raised?0xffc6c6c6:0xff8b8b8b);
            g.fill(x+1,y+1,x+w-2,y+2,raised?0xffffffff:0xff373737);
            g.fill(x+1,y+2,x+2,y+h-2,raised?0xffffffff:0xff373737);
            g.fill(x+2,y+h-2,x+w-1,y+h-1,raised?0xff555555:0xffffffff);
            g.fill(x+w-2,y+2,x+w-1,y+h-2,raised?0xff555555:0xffffffff);
        }
        // Render original pixel textures mapped to the actual facets, not a flat tint.
        private void textured(GuiGraphics g,List<Polygon> polygons,StoneSource source){
            if(minecraft.getResourceManager().getResource(source.guiTexture()).isEmpty()){
                for(var p:polygons)fill(g,p,p.color);return;
            }
            g.flush();
            com.mojang.blaze3d.systems.RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader);
            com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0,source.guiTexture());
            com.mojang.blaze3d.systems.RenderSystem.disableCull();
            var buffer=com.mojang.blaze3d.vertex.Tesselator.getInstance().begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.TRIANGLES,com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR);
            int count=0;
            for(var p:polygons){
                var face=cachedMesh.faces().stream().filter(f->f.plane()==p.face).findFirst().orElseThrow();
                var n=face.normal();var axis=net.minecraft.core.Direction.getNearest(n.x(),n.y(),n.z()).getAxis();
                int light=(int)(255*(.65+.35*Math.max(0,n.dot(new FractureGeometry.V(-.4,.75,.5).unit()))));
                for(int i=1;i+1<p.points.size();i++)for(P v:List.of(p.points.getFirst(),p.points.get(i),p.points.get(i+1))){
                    var q=v.original;float u=(float)(.5+(axis==net.minecraft.core.Direction.Axis.X?q.z():q.x())*.52);
                    float vv=(float)(.5-(axis==net.minecraft.core.Direction.Axis.Y?q.z():q.y())*.52);
                    buffer.addVertex(g.pose().last().pose(),(float)v.x,(float)v.y,0).setUv(u,vv).setColor(light,light,light,255);count++;
                }
            }
            if(count>0)com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(buffer.buildOrThrow());
            else {var unused=buffer.build();if(unused!=null)unused.close();}
            com.mojang.blaze3d.systems.RenderSystem.enableCull();
        }
        @Override public void render(GuiGraphics g,int mx,int my,float dt){
            g.fill(0,0,width,height,0x99000000);
            bevel(g,left,top,panelWidth,panelHeight,true);
            fitted(g,title,left+9,top+8,panelWidth-18,0xff404040);
            bevel(g,workLeft-1,workTop-1,workWidth+2,workHeight+2,false);
            g.fill(workLeft+1,workTop+1,workLeft+workWidth-1,workTop+workHeight-1,0xff555555);
            var s=shape();
            if(s==null){g.drawCenteredString(font,tr("initializing"),width/2,height/2,0xffeeeeee);return;}
            var source=StoneSource.of(minecraft.player.getMainHandItem());
            fitted(g,Component.translatable("worldlogicprimitive.material."+source.id),left+9,top+20,panelWidth-18,0xff555555);
            var polygons=polygons(s);var selected=pressed>=0?locked:target(polygons,mx,my);
            g.enableScissor(workLeft,workTop,workLeft+workWidth,workTop+workHeight);
            textured(g,polygons,source);
            for(var p:polygons)for(var crack:crackLines)if(crack.face()==p.face)line(g,project(crack.a()),project(crack.b()),0xff252525);
            if(selected!=null){P at=project(selected.point);int x=(int)at.x,y=(int)at.y;g.fill(x-4,y,x+5,y+1,0xffeeeeee);g.fill(x,y-4,x+1,y+5,0xffeeeeee);}
            g.disableScissor();
            double strength=pressed<0?0:Math.min(1,(System.nanoTime()-pressed)/1_000_000_000d);
            int row=workTop+workHeight+4;
            fitted(g,tr("direction",angle,azimuth),left+9,row,panelWidth-18,0xff404040);
            int barX=left+panelWidth-58;
            bevel(g,barX,row+11,49,7,false);g.fill(barX+2,row+13,barX+2+(int)(45*strength),row+16,0xffbba36e);
            if(System.nanoTime()<statusUntil)fitted(g,status,left+9,row+11,panelWidth-73,0xff404040);
            roleButton.active=pressed<0&&!awaiting();
            assembleButton.active=pressed<0&&!awaiting();
            fitted(g,tr("controls"),left+9,top+panelHeight-25,panelWidth-18,0xff404040);
            fitted(g,tr("controls2"),left+9,top+panelHeight-14,panelWidth-18,0xff404040);
            super.render(g,mx,my,dt);
        }
        private void fitted(GuiGraphics g,Component text,int x,int y,int available,int color){
            float scale=Math.min(1f,Math.max(1,available)/(float)Math.max(1,font.width(text)));
            g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(scale,scale,1);
            g.drawString(font,text,0,0,color,false);g.pose().popPose();
        }
        private void line(GuiGraphics g,P a,P b,int color){
            int steps=Math.max(1,(int)Math.ceil(Math.max(Math.abs(a.x-b.x),Math.abs(a.y-b.y))));
            for(int i=0;i<=steps;i++){double t=i/(double)steps;int x=(int)Math.round(a.x+(b.x-a.x)*t),y=(int)Math.round(a.y+(b.y-a.y)*t);g.fill(x,y,x+1,y+1,color);}
        }
        @Override public boolean mouseClicked(double x,double y,int button){
            if(super.mouseClicked(x,y,button))return true;
            var s=shape();if(s==null||x<workLeft||x>workLeft+workWidth||y<workTop||y>workTop+workHeight)return false;
            if(button==1){rotating=true;return true;}
            if(button!=0||awaiting()||pressed>=0)return false;
            Target hit=target(polygons(s),x,y);if(hit==null)return false;
            revision=s.revision();locked=hit;pressed=System.nanoTime();send(0,revision,hit.face,hit.point,angle);return true;
        }
        @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
            if(button==1&&rotating&&pressed<0){yaw+=dx*.012;pitch=Math.max(-1.5,Math.min(1.5,pitch+dy*.012));return true;}return false;
        }
        @Override public boolean mouseReleased(double x,double y,int button){
            if(button==1){rotating=false;return true;}
            if(button==0&&pressed>=0){waitingUntil=System.nanoTime()+1_500_000_000L;simple(1,revision);pressed=-1;locked=null;return true;}return super.mouseReleased(x,y,button);
        }
        @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
            if(pressed<0){if(hasShiftDown())azimuth=Math.floorMod(azimuth+(int)Math.signum(vertical)*15,360);else angle=Math.max(0,Math.min(85,angle+(int)Math.signum(vertical)*3));}return true;
        }
        @Override public void removed(){if(minecraft!=null&&minecraft.getConnection()!=null)simple(3,0);pressed=-1;super.removed();}
    }
}
