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
        if(!e.getLevel().isClientSide||e.getHand()!=InteractionHand.MAIN_HAND||!e.getEntity().isShiftKeyDown()||!FractureApi.held(e.getEntity().getMainHandItem(),e.getEntity().getOffhandItem()))return;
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
        private net.minecraft.world.item.ItemStack cachedHammer=net.minecraft.world.item.ItemStack.EMPTY;
        private double hammerFactor=Double.NaN;
        private long waitingUntil=-1,statusUntil=-1;
        private int expectedRevision=-1;
        private Component status=Component.empty();
        private FractureGeometry.Shape cachedShape;private FractureGeometry.Mesh cachedMesh;private FractureGeometry.Quality cachedQuality;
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
        private void refresh(FractureGeometry.Shape shape){if(!shape.equals(cachedShape)){cachedShape=shape;cachedMesh=FractureGeometry.mesh(shape);cachedQuality=FractureGeometry.quality(shape);crackLines=FractureGeometry.crackSegments(shape);}}
        @Override public void tick(){
            if(minecraft==null||minecraft.player==null||!FractureApi.held(minecraft.player.getMainHandItem(),minecraft.player.getOffhandItem()))onClose();
        }
        private P project(FractureGeometry.V v){
            double x=Math.cos(yaw)*v.x()+Math.sin(yaw)*v.z(),z=-Math.sin(yaw)*v.x()+Math.cos(yaw)*v.z();
            double y=Math.cos(pitch)*v.y()-Math.sin(pitch)*z;z=Math.sin(pitch)*v.y()+Math.cos(pitch)*z;
            double scale=Math.min(105,Math.min(width*.26,height*.25));return new P(width*.40+x*scale,height*.47-y*scale,z,v);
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
        @Override public void render(GuiGraphics g,int mx,int my,float dt){
            g.fill(0,0,width,height,0xda151917);g.fill(9,24,width-9,height-32,0xff262b28);
            fitted(g,title,13,10,Math.max(30,width-140),0xffe6e1d3);
            if(System.nanoTime()<statusUntil)fitted(g,status,13,25,width/2-20,0xffe6c591);
            var s=shape();if(s==null){g.drawCenteredString(font,tr("initializing"),width/2,height/2,0xffdddddd);return;}
            var polygons=polygons(s);var selected=pressed>=0?locked:target(polygons,mx,my);
            double strength=pressed<0?.45:Math.min(1,(System.nanoTime()-pressed)/1_000_000_000d);
            FractureGeometry.Preview plan=null;
            if(selected!=null&&FractureGeometry.validTarget(s,selected.face,selected.point)){
                var hammer=minecraft.player.getOffhandItem();
                if(!net.minecraft.world.item.ItemStack.isSameItemSameComponents(hammer,cachedHammer)){
                    cachedHammer=hammer.copy();hammerFactor=FractureApi.impactFactor(hammer,.5);
                }
                if(Double.isFinite(hammerFactor))plan=FractureGeometry.preview(s,selected.face,selected.point,strength,angle,azimuth,hammerFactor);
            }
            for(var p:polygons){
                fill(g,p,p.color);
                if(plan!=null){
                    var face=cachedMesh.faces().stream().filter(f->f.plane()==p.face).findFirst().orElseThrow();
                    var removed=FractureGeometry.predictedRemoval(face,plan);
                    if(removed.size()>=3)fill(g,new Polygon(p.face,removed.stream().map(this::project).toList(),p.depth,p.color),plan.predictedDamage()>=48?0x99bc6047:0x99d1ae65);
                }
                for(var line:crackLines)if(line.face()==p.face)line(g,project(line.a()),project(line.b()),line.severity()>=450?0xff392c25:0xff51443b);
            }
            if(selected!=null){
                P at=project(selected.point);g.fill((int)at.x-2,(int)at.y-2,(int)at.x+3,(int)at.y+3,0xffffd990);
                if(plan!=null){
                    var n=plan.cut().n().unit();P direction=project(selected.point.add(n.mul(.25)));
                    line(g,at,direction,0xffe7ce96);
                }
            }
            var q=FractureGeometry.evaluate(s,kind);int x=Math.max(width/2+20,width-116),y=29;
            y=stat(g,x,y,"sharp",q.edge());y=stat(g,x,y,"thickness",q.section());y=stat(g,x,y,"integrity",q.integrity());y=stat(g,x,y,"balance",q.balance());y=stat(g,x,y,"mount",q.mounting());y=stat(g,x,y,"remaining",q.remaining());
            fitted(g,kind==FractureGeometry.ToolKind.SWORD?tr("combat_stats",String.format(Locale.ROOT,"%.1f",Math.round(q.attackDamage())+2d),q.durability()):tr("stats",String.format(Locale.ROOT,"%.2f",q.speed()),q.durability()),x,y+3,width-x-12,0xffe6e1d3);
            int kx=width-116;g.fill(kx,8,width-12,21,0xff424a42);
            g.drawCenteredString(font,tr("kind."+kind.id()),(kx+width-12)/2,10,0xffe8ddc1);
            fitted(g,tr("direction",angle,azimuth),13,height-72,Math.max(50,width-134),0xffddd4bf);
            if(plan!=null)fitted(g,tr("risk",Math.min(100,plan.predictedDamage()/2)),13,height-60,Math.max(50,width-134),plan.predictedDamage()>=48?0xffef9270:0xffc7c9bd);
            g.fill(13,height-45,113,height-40,0xff454b43);g.fill(13,height-45,13+(int)(100*(pressed<0?0:strength)),height-40,0xffc7a364);
            fitted(g,tr("controls"),13,height-25,width-26,0xffe6e1d3);
            fitted(g,tr("controls2"),13,height-14,width-26,0xffc7c9bd);
            int bx=width-110,by=height-56;g.fill(bx,by,width-12,by+19,q.usable()&&!awaiting()?0xff5d7757:0xff414541);
            g.drawCenteredString(font,tr("assemble"),(bx+width-12)/2,by+5,0xffeeeeee);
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
        private int stat(GuiGraphics g,int x,int y,String key,double amount){fitted(g,tr(key),x,y,width-x-12,0xffc7c9bd);int w=Math.max(20,width-x-14);g.fill(x,y+9,x+w,y+11,0xff424844);g.fill(x,y+9,x+(int)(w*amount),y+11,0xff9aab79);return y+14;}
        @Override public boolean mouseClicked(double x,double y,int button){
            var s=shape();if(s==null)return false;
            if(button==1){rotating=true;return true;}
            if(button!=0)return false;
            if(awaiting())return true;
            if(pressed<0&&x>=width-116&&x<=width-12&&y>=8&&y<=21){
                var kinds=FractureGeometry.ToolKind.values();kind=kinds[(kind.ordinal()+1)%kinds.length];return true;
            }
            if(x>=width-110&&x<=width-12&&y>=height-56&&y<=height-37){refresh(s);if(pressed<0&&FractureGeometry.evaluate(s,kind).usable()){waitingUntil=System.nanoTime()+1_500_000_000L;send(2,s.revision(),kind.ordinal(),new FractureGeometry.V(0,0,0),0);}return true;}
            if(pressed>=0)return true;
            Target hit=target(polygons(s),x,y);if(hit==null)return false;
            revision=s.revision();locked=hit;pressed=System.nanoTime();send(0,revision,hit.face,hit.point,angle);return true;
        }
        @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
            if(button==1&&rotating&&pressed<0){yaw+=dx*.012;pitch=Math.max(-1.5,Math.min(1.5,pitch+dy*.012));return true;}return false;
        }
        @Override public boolean mouseReleased(double x,double y,int button){
            if(button==1){rotating=false;return true;}
            if(button==0&&pressed>=0){waitingUntil=System.nanoTime()+1_500_000_000L;simple(1,revision);pressed=-1;locked=null;return true;}return false;
        }
        @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
            if(pressed<0){if(hasShiftDown())azimuth=Math.floorMod(azimuth+(int)Math.signum(vertical)*15,360);else angle=Math.max(0,Math.min(85,angle+(int)Math.signum(vertical)*3));}return true;
        }
        @Override public void removed(){if(minecraft!=null&&minecraft.getConnection()!=null)simple(3,0);pressed=-1;super.removed();}
    }
}
