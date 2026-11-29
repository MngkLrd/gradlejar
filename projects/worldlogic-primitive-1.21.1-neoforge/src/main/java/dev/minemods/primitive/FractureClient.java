package dev.minemods.primitive;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
        private net.minecraft.world.item.Item cachedHammerItem;private StoneSource cachedImpactSource;private double cachedImpactFactor=1;
        private int left,top,panelWidth,panelHeight,workLeft,workTop,workWidth,workHeight;
        private static final ResourceLocation WORK_SURFACE=ResourceLocation.withDefaultNamespace("textures/block/spruce_planks.png");
        private final List<FractureGeometry.ToolKind> roleKinds=List.of(FractureGeometry.ToolKind.SWORD,FractureGeometry.ToolKind.AXE,FractureGeometry.ToolKind.PICKAXE,FractureGeometry.ToolKind.HOE);
        private final List<net.minecraft.client.gui.components.Button> roleButtons=new ArrayList<>();
        private final int[] roleButtonX=new int[4];
        private int roleButtonWidth,roleButtonY;
        private net.minecraft.client.gui.components.Button assembleButton;
        @Override protected void init(){
            panelWidth=Math.min(360,width-12);panelHeight=Math.min(260,height-12);
            left=(width-panelWidth)/2;top=(height-panelHeight)/2;
            workLeft=left+12;workTop=top+39;workWidth=panelWidth-24;workHeight=Math.max(28,panelHeight-150);
            int innerLeft=left+12,innerWidth=panelWidth-24,gap=3;
            int actionWidth=Math.min(88,Math.max(68,innerWidth/4));
            roleButtonWidth=Math.max(1,(innerWidth-actionWidth-gap*4)/4);
            roleButtonY=top+panelHeight-62;
            roleButtons.clear();
            int x=innerLeft;
            for(int i=0;i<roleKinds.size();i++){
                final var selectedKind=roleKinds.get(i);
                roleButtonX[i]=x;
                roleButtons.add(addRenderableWidget(net.minecraft.client.gui.components.Button.builder(tr("kind."+selectedKind.id()),button->{
                    if(pressed<0&&!awaiting())kind=selectedKind;
                }).bounds(x,roleButtonY,roleButtonWidth,20).build()));
                x+=roleButtonWidth+gap;
            }
            int assembleWidth=Math.max(1,innerLeft+innerWidth-x+gap);
            assembleButton=addRenderableWidget(net.minecraft.client.gui.components.Button.builder(tr("assemble"),button->{
                var s=shape();if(s==null||pressed>=0||awaiting())return;
                waitingUntil=System.nanoTime()+1_500_000_000L;send(2,s.revision(),kind.ordinal(),new FractureGeometry.V(0,0,0),0);
            }).bounds(x-gap,roleButtonY,assembleWidth,20).build());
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
            if(message.op()==2&&result==FractureApi.Outcome.ASSEMBLED){
                waitingUntil=-1;expectedRevision=-1;pressed=-1;locked=null;
                if(minecraft!=null)minecraft.setScreen(null);
                return;
            }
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
            var held=minecraft.player.getMainHandItem();
            return Primitive.isBlank(held)?FractureData.read(held).orElse(null):null;
        }
        private double impactFactor(StoneSource source){
            if(minecraft==null||minecraft.player==null)return 1;
            var hammer=minecraft.player.getOffhandItem();if(hammer.isEmpty())return 1;
            if(cachedHammerItem!=hammer.getItem()||cachedImpactSource!=source){
                cachedHammerItem=hammer.getItem();cachedImpactSource=source;
                double factor=FractureApi.impactFactor(hammer,.45,source);
                cachedImpactFactor=Double.isFinite(factor)?factor:1;
            }
            return cachedImpactFactor;
        }
        private void refresh(FractureGeometry.Shape shape){if(!shape.equals(cachedShape)){cachedShape=shape;cachedMesh=FractureGeometry.mesh(shape);crackLines=FractureGeometry.crackSegments(shape);}}
        @Override public void tick(){
            if(minecraft==null||minecraft.player==null||!FractureApi.held(minecraft.player.getMainHandItem(),minecraft.player.getOffhandItem()))onClose();
        }
        private P project(FractureGeometry.V v){
            double x=Math.cos(yaw)*v.x()+Math.sin(yaw)*v.z(),z=-Math.sin(yaw)*v.x()+Math.cos(yaw)*v.z();
            double y=Math.cos(pitch)*v.y()-Math.sin(pitch)*z;z=Math.sin(pitch)*v.y()+Math.cos(pitch)*z;
            double scale=Math.min(workWidth*.44,workHeight*.62);return new P(workLeft+workWidth*.5+x*scale,workTop+workHeight*.5-y*scale,z,v);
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
        private void drawCutPreview(GuiGraphics g,List<Polygon> visible,FractureGeometry.Preview plan){
            if(plan.glance()||cachedMesh==null)return;
            for(var polygon:visible){
                var face=cachedMesh.faces().stream().filter(f->f.plane()==polygon.face).findFirst().orElse(null);
                if(face==null)continue;
                var removed=FractureGeometry.predictedRemoval(face,plan);
                if(removed.size()<3)continue;
                var projected=removed.stream().map(this::project).toList();
                fill(g,new Polygon(polygon.face,projected,polygon.depth,0),0x55ff9638);
                for(int i=0;i<projected.size();i++){
                    P a=projected.get(i),b=projected.get((i+1)%projected.size());
                    if(Math.abs(plan.cut().n().dot(a.original)-plan.cut().offset())<.004
                        &&Math.abs(plan.cut().n().dot(b.original)-plan.cut().offset())<.004)
                        line(g,a,b,0xffffa044);
                }
            }
        }
        private void drawPanel(GuiGraphics g){
            g.fill(left,top,left+panelWidth,top+panelHeight,0xff0d0b08);
            g.fill(left+1,top+1,left+panelWidth-1,top+panelHeight-1,0xff806a49);
            g.fill(left+2,top+2,left+panelWidth-2,top+panelHeight-2,0xff26221c);
            g.fill(left+4,top+4,left+panelWidth-4,top+panelHeight-4,0xff302b24);
            g.enableScissor(left+4,top+4,left+panelWidth-4,top+29);
            if(minecraft.getResourceManager().getResource(WORK_SURFACE).isPresent()){
                for(int y=top+4;y<top+29;y+=16)
                    for(int x=left+4;x<left+panelWidth-4;x+=16)
                        g.blit(WORK_SURFACE,x,y,0,0,16,16,16,16);
                g.fill(left+4,top+4,left+panelWidth-4,top+29,0x88000000);
            }else{
                g.fill(left+4,top+4,left+panelWidth-4,top+29,0xff42382b);
            }
            g.disableScissor();
            g.fill(left+12,top+31,left+panelWidth-12,top+32,0xff766044);
        }
        private void drawWorkSurface(GuiGraphics g){
            g.fill(workLeft-2,workTop-2,workLeft+workWidth+2,workTop+workHeight+2,0xff171411);
            g.fill(workLeft-1,workTop-1,workLeft+workWidth+1,workTop+workHeight+1,0xff8b7658);
            g.enableScissor(workLeft,workTop,workLeft+workWidth,workTop+workHeight);
            if(minecraft.getResourceManager().getResource(WORK_SURFACE).isPresent()){
                for(int y=workTop;y<workTop+workHeight;y+=16)
                    for(int x=workLeft;x<workLeft+workWidth;x+=16)
                        g.blit(WORK_SURFACE,x,y,0,0,16,16,16,16);
                g.fill(workLeft,workTop,workLeft+workWidth,workTop+workHeight,0x77000000);
            }else{
                g.fill(workLeft,workTop,workLeft+workWidth,workTop+workHeight,0xff39332c);
            }
            g.disableScissor();
        }
        private void drawShadow(GuiGraphics g){
            int center=workLeft+workWidth/2,base=workTop+(workHeight*3)/4;
            for(int i=0;i<5;i++){
                int half=13+i*4;
                g.fill(center-half,base+i,center+half,base+i+1,0x44000000);
            }
        }
        private void drawAngleGauge(GuiGraphics g,int x,int y,int w,int value){
            int width=Math.max(24,w);
            g.fill(x,y+3,x+width,y+7,0xff211f1c);
            g.fill(x,y+3,x+width,y+4,0xff766b58);
            int marker=x+1+Math.round((width-3)*Math.max(0,Math.min(85,value))/85f);
            g.fill(marker,y,marker+2,y+10,0xffe0bd72);
        }
        private void drawCompass(GuiGraphics g,int x,int y,int direction){
            g.fill(x,y,x+16,y+16,0xff211f1b);
            g.fill(x+1,y+1,x+15,y+15,0xff72634b);
            g.fill(x+2,y+2,x+14,y+14,0xff302d28);
            int cx=x+8,cy=y+8;
            g.fill(cx, y+3, cx+1, y+13, 0xff716957);
            g.fill(x+3, cy, x+13, cy+1, 0xff716957);
            double radians=Math.toRadians(direction-90);
            int ex=cx+(int)Math.round(Math.cos(radians)*5);
            int ey=cy+(int)Math.round(Math.sin(radians)*5);
            line(g,new P(cx,cy,0,null),new P(ex,ey,0,null),0xffe1c17a);
            g.fill(cx-1,cy-1,cx+2,cy+2,0xfff0e2c2);
        }
        private void drawCharge(GuiGraphics g,int x,int y,double strength){
            int filled=(int)Math.ceil(Math.max(0,Math.min(1,strength))*10);
            for(int i=0;i<10;i++){
                int sx=x+i*5;
                g.fill(sx,y,sx+3,y+5,i<filled?0xffd5ad63:0xff302b23);
                g.fill(sx,y+4,sx+3,y+5,i<filled?0xfff0d18a:0xff171512);
            }
        }
        // Render original pixel textures mapped to the actual facets, not a flat tint.
        private void textured(GuiGraphics g,List<Polygon> polygons,StoneSource source){
            if(polygons.isEmpty())return;
            if(minecraft.getResourceManager().getResource(source.guiTexture()).isEmpty()){
                for(var p:polygons)fill(g,p,p.color);return;
            }
            g.flush();
            com.mojang.blaze3d.systems.RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader);
            com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0,source.guiTexture());
            com.mojang.blaze3d.systems.RenderSystem.disableCull();
            var buffer=com.mojang.blaze3d.vertex.Tesselator.getInstance().begin(com.mojang.blaze3d.vertex.VertexFormat.Mode.TRIANGLES,com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_TEX_COLOR);
             for(var p:polygons){
                var face=cachedMesh.faces().stream().filter(f->f.plane()==p.face).findFirst().orElseThrow();
                var n=face.normal();var axis=net.minecraft.core.Direction.getNearest(n.x(),n.y(),n.z()).getAxis();
                int light=(int)(255*(.65+.35*Math.max(0,n.dot(new FractureGeometry.V(-.4,.75,.5).unit()))));
                for(int i=1;i+1<p.points.size();i++)for(P v:List.of(p.points.getFirst(),p.points.get(i),p.points.get(i+1))){
                    var q=v.original;float u=(float)(.5+(axis==net.minecraft.core.Direction.Axis.X?q.z():q.x())*.52);
                    float vv=(float)(.5-(axis==net.minecraft.core.Direction.Axis.Y?q.z():q.y())*.52);
                    buffer.addVertex(g.pose().last().pose(),(float)v.x,(float)v.y,0).setUv(u,vv).setColor(light,light,light,255);
                }
            }
            com.mojang.blaze3d.vertex.BufferUploader.drawWithShader(buffer.buildOrThrow());
            com.mojang.blaze3d.systems.RenderSystem.enableCull();
        }
        @Override public void render(GuiGraphics g,int mx,int my,float dt){
            renderBackground(g,mx,my,dt);
            drawPanel(g);
            if(minecraft!=null&&minecraft.player!=null){
                g.renderItem(minecraft.player.getMainHandItem(),left+12,top+8);
            }
            g.drawString(font,title,left+34,top+8,0xfff1eee6,false);
            var held=minecraft!=null&&minecraft.player!=null?minecraft.player.getMainHandItem():net.minecraft.world.item.ItemStack.EMPTY;
            var source=StoneSource.of(held);
            g.drawString(font,Component.translatable("worldlogicprimitive.material."+source.id),left+34,top+19,0xffb9b1a3,false);
            drawWorkSurface(g);

            var s=shape();
            if(s==null){
                g.drawCenteredString(font,tr("initializing"),workLeft+workWidth/2,workTop+workHeight/2,0xffeee8dc);
            }else{
                var polygons=polygons(s);
                var selected=pressed>=0?locked:target(polygons,mx,my);
                g.enableScissor(workLeft,workTop,workLeft+workWidth,workTop+workHeight);
                drawShadow(g);
                textured(g,polygons,source);
                if(selected!=null){
                    double force=pressed<0?.45:Math.min(1,(System.nanoTime()-pressed)/1_000_000_000d);
                    try{
                        var plan=FractureGeometry.preview(s,selected.face,selected.point,force,angle,azimuth,impactFactor(source));
                        drawCutPreview(g,polygons,plan);
                    }catch(IllegalArgumentException ignored){}
                }
                for(var p:polygons)for(var crack:crackLines)if(crack.face()==p.face)line(g,project(crack.a()),project(crack.b()),0xff211d18);
                if(selected!=null){
                    P at=project(selected.point);int x=(int)at.x,y=(int)at.y;
                    g.fill(x-4,y,x+5,y+1,0xfff0d7a0);
                    g.fill(x,y-4,x+1,y+5,0xfff0d7a0);
                }
                g.disableScissor();

                int row=workTop+workHeight+5;
                g.drawString(font,tr("angle",angle),left+12,row,0xffe4ded2,false);
                drawAngleGauge(g,left+128,row+1,panelWidth-172,angle);
                drawCompass(g,left+panelWidth-32,row-2,azimuth);
                double strength=pressed<0?0:Math.min(1,(System.nanoTime()-pressed)/1_000_000_000d);
                drawCharge(g,left+12,row+12,strength);
                if(System.nanoTime()<statusUntil)g.drawString(font,status,left+68,row+10,0xffe1d0aa,false);
            }

            boolean canInteract=s!=null&&pressed<0&&!awaiting();
            for(var button:roleButtons)button.active=canInteract;
            assembleButton.active=canInteract&&FractureGeometry.evaluate(s,kind).usable();
            // Screen.render() invokes renderBackground again in 1.21.1; render only the widgets so the knapping preview stays sharp.
            for(var button:roleButtons)button.render(g,mx,my,dt);
            assembleButton.render(g,mx,my,dt);

            int active=roleKinds.indexOf(kind);
            if(active>=0){
                int x=roleButtonX[active];
                g.fill(x+3,roleButtonY+18,x+roleButtonWidth-3,roleButtonY+20,0xffd8b36d);
            }
            g.drawString(font,tr("controls"),left+12,top+panelHeight-34,0xffc7c0b4,false);
            g.drawString(font,tr("controls2"),left+12,top+panelHeight-23,0xff999187,false);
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
        @Override public void removed(){if(pressed>=0&&minecraft!=null&&minecraft.getConnection()!=null)simple(3,0);pressed=-1;super.removed();}
    }
}
