package dev.minemods.worldlogic.fauna.client;

import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import dev.minemods.worldlogic.fauna.animation.FaunaMotionClips;
import dev.minemods.worldlogic.fauna.animation.FaunaRoutineClips;
import dev.minemods.worldlogic.fauna.animation.FaunaRoutineClips.Routine;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Vector3f;
import java.lang.reflect.Field;
import java.util.*;
import java.io.InputStream;
import javax.imageio.ImageIO;

/** Checks the actual baked polygons, including CubeDeformation, in animated poses. */
public final class FaunaGeometryContractTest {
    private static final Field CUBES=field(ModelPart.class,"cubes"),CHILDREN=field(ModelPart.class,"children");
    private static final Field POLYGONS=field(ModelPart.Cube.class,"polygons");
    private static final Field VERTICES=field(POLYGONS.getType().getComponentType(),"vertices");
    private static final Field POSITION=field(VERTICES.getType().getComponentType(),"pos");
    private static final Field VX=field(Vector3f.class,"x"),VY=field(Vector3f.class,"y"),VZ=field(Vector3f.class,"z");
    private static final Field GAIT_OFFSETS=field(FaunaModel.class,"gaitOffsets"),STEP_AMPLITUDE=field(FaunaModel.class,"stepAmplitude"),TAIL_SWING=field(FaunaModel.class,"tailSwing");
    private static final double PLANE_EPS=.0001,AREA_EPS=.001,PROBE=.002,JOINT_EPS=.005;
    private static int checkedPoses;
    private static final Map<String,String> VISIBLE_OVERLAYS=new TreeMap<>(); private static final Set<String> JOINT_GAPS=new TreeSet<>();
    private FaunaGeometryContractTest(){}
    private static Field field(Class<?> owner,String name){
        try{Field f=owner.getDeclaredField(name);f.setAccessible(true);return f;}
        catch(ReflectiveOperationException e){throw new ExceptionInInitializerError(e);}
    }
    private static V vector(Object value)throws IllegalAccessException{return new V(VX.getFloat(value),VY.getFloat(value),VZ.getFloat(value));}
    private record V(double x,double y,double z){
        V add(V b){return new V(x+b.x,y+b.y,z+b.z);} V sub(V b){return new V(x-b.x,y-b.y,z-b.z);}
        V mul(double s){return new V(x*s,y*s,z*s);} double dot(V b){return x*b.x+y*b.y+z*b.z;}
        V cross(V b){return new V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        double length(){return Math.sqrt(dot(this));} V unit(){double n=length();return n<1e-12?new V(0,0,0):mul(1/n);}
    }
    private record M(double[][] r,V t){
        V point(V p){return new V(t.x()+r[0][0]*p.x()+r[0][1]*p.y()+r[0][2]*p.z(),
            t.y()+r[1][0]*p.x()+r[1][1]*p.y()+r[1][2]*p.z(),t.z()+r[2][0]*p.x()+r[2][1]*p.y()+r[2][2]*p.z());}
        V axis(int i){return new V(r[0][i],r[1][i],r[2][i]);}
    }
    private static double[][] mul(double[][] a,double[][] b){
        double[][] c=new double[3][3];for(int i=0;i<3;i++)for(int j=0;j<3;j++)for(int k=0;k<3;k++)c[i][j]+=a[i][k]*b[k][j];return c;
    }
    private static double[][] rotation(float x,float y,float z){
        double cx=Math.cos(x),sx=Math.sin(x),cy=Math.cos(y),sy=Math.sin(y),cz=Math.cos(z),sz=Math.sin(z);
        return mul(mul(new double[][]{{cz,-sz,0},{sz,cz,0},{0,0,1}},new double[][]{{cy,0,sy},{0,1,0},{-sy,0,cy}}),new double[][]{{1,0,0},{0,cx,-sx},{0,sx,cx}});
    }
    private static M compose(M parent,ModelPart part){
        double[][] r=mul(parent.r(),mul(rotation(part.xRot,part.yRot,part.zRot),new double[][]{{part.xScale,0,0},{0,part.yScale,0},{0,0,part.zScale}}));
        return new M(r,parent.point(new V(part.x,part.y,part.z)));
    }
    private static final class Node{
        final String name;final ModelPart part;final Node parent;final List<Object> cubes;final List<Node> children=new ArrayList<>();
        Node(String name,ModelPart part,Node parent,List<Object> cubes){this.name=name;this.part=part;this.parent=parent;this.cubes=cubes;}
    }
    private static Node tree(ModelPart part,String name,Node parent)throws IllegalAccessException{
        @SuppressWarnings("unchecked") List<Object> cubes=(List<Object>)CUBES.get(part);
        Node node=new Node(name,part,parent,List.copyOf(cubes));
        @SuppressWarnings("unchecked") Map<String,ModelPart> children=(Map<String,ModelPart>)CHILDREN.get(part);
        for(var e:children.entrySet())node.children.add(tree(e.getValue(),e.getKey(),node));
        return node;
    }
    private record Face(Box box,String name,V[] vertices,V normal){}
    private static final class Box{
        final Node node;final M transform;final V min,max,center;final V[] axes=new V[3];final double[] half=new double[3];
        final double[] worldMin={Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY};
        final double[] worldMax={Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY};
        final List<Face> faces=new ArrayList<>();
        Box(Node node,Object cube,M transform)throws IllegalAccessException{
            this.node=node;this.transform=transform;
            Object[] polygons=(Object[])POLYGONS.get(cube);
            List<V[]> localFaces=new ArrayList<>();
            double[] lo={Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY,Double.POSITIVE_INFINITY};
            double[] hi={Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY,Double.NEGATIVE_INFINITY};
            for(Object polygon:polygons){
                Object[] vertices=(Object[])VERTICES.get(polygon);V[] local=new V[vertices.length];
                for(int i=0;i<vertices.length;i++){
                    local[i]=vector(POSITION.get(vertices[i]));
                    lo[0]=Math.min(lo[0],local[i].x());lo[1]=Math.min(lo[1],local[i].y());lo[2]=Math.min(lo[2],local[i].z());
                    hi[0]=Math.max(hi[0],local[i].x());hi[1]=Math.max(hi[1],local[i].y());hi[2]=Math.max(hi[2],local[i].z());
                }
                localFaces.add(local);
            }
            min=new V(lo[0],lo[1],lo[2]);max=new V(hi[0],hi[1],hi[2]);
            center=transform.point(min.add(max).mul(.5));
            for(int i=0;i<3;i++){V axis=transform.axis(i);double scale=axis.length();axes[i]=axis.unit();half[i]=(hi[i]-lo[i])*.5*scale;}
            for(int f=0;f<localFaces.size();f++){
                V[] world=new V[localFaces.get(f).length];
                for(int i=0;i<world.length;i++){
                    world[i]=transform.point(localFaces.get(f)[i]);
                    worldMin[0]=Math.min(worldMin[0],world[i].x());worldMin[1]=Math.min(worldMin[1],world[i].y());worldMin[2]=Math.min(worldMin[2],world[i].z());
                    worldMax[0]=Math.max(worldMax[0],world[i].x());worldMax[1]=Math.max(worldMax[1],world[i].y());worldMax[2]=Math.max(worldMax[2],world[i].z());
                }
                V normal=world[1].sub(world[0]).cross(world[2].sub(world[0])).unit();
                V faceCenter=Arrays.stream(world).reduce(new V(0,0,0),V::add).mul(1.0/world.length);
                if(normal.dot(faceCenter.sub(center))<0)normal=normal.mul(-1);
                faces.add(new Face(this,"face"+f,world,normal));
            }
        }
        boolean contains(V p){
            V d=p.sub(center);
            for(int i=0;i<3;i++)if(Math.abs(d.dot(axes[i]))>=half[i]-1e-6)return false;
            return true;
        }
        boolean aabbOverlaps(Box b){
            for(int i=0;i<3;i++)if(worldMax[i]<b.worldMin[i]-PLANE_EPS||b.worldMax[i]<worldMin[i]-PLANE_EPS)return false;
            return true;
        }
    }
    private static List<Box> boxes(Node root)throws IllegalAccessException{
        List<Box> out=new ArrayList<>();collect(root,new M(new double[][]{{1,0,0},{0,1,0},{0,0,1}},new V(0,0,0)),out);return out;
    }
    private static void collect(Node node,M parent,List<Box> out)throws IllegalAccessException{
        M t=compose(parent,node.part);for(Object cube:node.cubes)out.add(new Box(node,cube,t));
        for(Node child:node.children)collect(child,t,out);
    }
    private record V2(double x,double y){}
    private static double signedArea(List<V2> p){double a=0;for(int i=0;i<p.size();i++){V2 x=p.get(i),y=p.get((i+1)%p.size());a+=x.x*y.y-y.x*x.y;}return a*.5;}
    private static List<V2> project(V[] p,V origin,V u,V v){
        List<V2> out=new ArrayList<>(p.length);for(V x:p){V d=x.sub(origin);out.add(new V2(d.dot(u),d.dot(v)));}return out;
    }
    private static List<V2> clip(List<V2> subject,List<V2> clip){
        List<V2> out=new ArrayList<>(subject);double sign=signedArea(clip)>=0?1:-1;
        for(int i=0;i<clip.size();i++){
            V2 a=clip.get(i),b=clip.get((i+1)%clip.size());List<V2> input=out;out=new ArrayList<>();
            for(int j=0;j<input.size();j++){
                V2 p=input.get(j),q=input.get((j+1)%input.size());
                double dp=sign*((b.x-a.x)*(p.y-a.y)-(b.y-a.y)*(p.x-a.x));
                double dq=sign*((b.x-a.x)*(q.y-a.y)-(b.y-a.y)*(q.x-a.x));
                if(dp>=-1e-7&&dq>=-1e-7)out.add(q);
                else if(dp>=-1e-7&&dq< -1e-7){double t=dp/(dp-dq);out.add(new V2(p.x+(q.x-p.x)*t,p.y+(q.y-p.y)*t));}
                else if(dp< -1e-7&&dq>=-1e-7){double t=dp/(dp-dq);out.add(new V2(p.x+(q.x-p.x)*t,p.y+(q.y-p.y)*t));out.add(q);}
            }
        }
        return out;
    }
    private static V lift(V o,V u,V v,V2 p){return o.add(u.mul(p.x)).add(v.mul(p.y));}
    private static boolean visible(Face f,V p,List<Box> boxes){
        V probe=p.add(f.normal().mul(PROBE));for(Box b:boxes)if(b!=f.box()&&b.contains(probe))return false;return true;
    }
    private static void noVisibleCoplanarOverlays(List<Box> boxes,String context){
        for(int i=0;i<boxes.size();i++)for(int j=i+1;j<boxes.size();j++){
            Box a=boxes.get(i),b=boxes.get(j);if(!a.aabbOverlaps(b))continue;
            for(Face fa:a.faces)for(Face fb:b.faces){
                if(fa.normal().dot(fb.normal())<.999999)continue;
                V origin=fa.vertices()[0];if(Math.abs(fa.normal().dot(fb.vertices()[0].sub(origin)))>PLANE_EPS)continue;
                V u=fa.vertices()[1].sub(origin).unit(),v=fa.vertices()[3].sub(origin).unit();
                List<V2> overlap=clip(project(fa.vertices(),origin,u,v),project(fb.vertices(),origin,u,v));
                if(overlap.size()<3||Math.abs(signedArea(overlap))<AREA_EPS)continue;
                V2 center=new V2(overlap.stream().mapToDouble(V2::x).average().orElse(0),overlap.stream().mapToDouble(V2::y).average().orElse(0));
                List<V> samples=new ArrayList<>();samples.add(lift(origin,u,v,center));
                for(int k=0;k<overlap.size();k++){V2 p=overlap.get(k),q=overlap.get((k+1)%overlap.size());samples.add(lift(origin,u,v,new V2((p.x+q.x)*.5,(p.y+q.y)*.5)));}
                for(V p:samples)if(visible(fa,p,boxes)&&visible(fb,p,boxes)){
                    String key=context.split("/")[0]+": "+fa.box().node.name+"/"+fa.name()+" <-> "+fb.box().node.name+"/"+fb.name();
                    V n=fa.normal();
                    String axis=Math.abs(n.x())>=Math.abs(n.y())&&Math.abs(n.x())>=Math.abs(n.z())?(n.x()<0?"-X":"+X"):
                        Math.abs(n.y())>=Math.abs(n.z())?(n.y()<0?"-Y":"+Y"):(n.z()<0?"-Z":"+Z");
                    VISIBLE_OVERLAYS.putIfAbsent(key,axis);
                }
            }
        }
    }
    private static double penetration(Box a,Box b){
        V d=b.center.sub(a.center);List<V> axes=new ArrayList<>(15);axes.addAll(List.of(a.axes));axes.addAll(List.of(b.axes));
        for(V x:a.axes)for(V y:b.axes)axes.add(x.cross(y));
        double min=Double.POSITIVE_INFINITY;
        for(V axis:axes){double length=axis.length();if(length<1e-8)continue;V n=axis.mul(1/length);double ra=0,rb=0;
            for(int i=0;i<3;i++){ra+=a.half[i]*Math.abs(n.dot(a.axes[i]));rb+=b.half[i]*Math.abs(n.dot(b.axes[i]));}
            min=Math.min(min,ra+rb-Math.abs(d.dot(n)));
        }return min;
    }
    private static void noJointGaps(Node root,List<Box> boxes,String context){
        Map<Node,List<Box>> byNode=new IdentityHashMap<>();for(Box b:boxes)byNode.computeIfAbsent(b.node,k->new ArrayList<>()).add(b);
        for(var entry:byNode.entrySet()){
            Node node=entry.getKey();if(node.parent==null)continue;List<Box> ancestors=new ArrayList<>();
            for(Node p=node.parent;p!=null;p=p.parent)ancestors.addAll(byNode.getOrDefault(p,List.of()));
            if(ancestors.isEmpty())continue;
            for(Box child:entry.getValue()){double best=Double.NEGATIVE_INFINITY;for(Box parent:ancestors)best=Math.max(best,penetration(child,parent));
                if(best< -JOINT_EPS)JOINT_GAPS.add(context.split("/")[0]+": "+node.name+" ("+best+" px)");
            }
        }
    }
    private static void verify(Node root,String context)throws Exception{
        List<Box> boxes=boxes(root);noVisibleCoplanarOverlays(boxes,context);noJointGaps(root,boxes,context);checkedPoses++;
    }
    private static Node find(Node node,String name){
        if(node.name.equals(name))return node;
        for(Node child:node.children){Node found=find(child,name);if(found!=null)return found;}
        return null;
    }
    private static void verifySaigaEyeVisibility()throws Exception{
        ModelPart root=FaunaModel.createLayer(FaunaSpecies.SAIGA).bakeRoot();
        Node tree=tree(root,"root",null);List<Box> all=boxes(tree);
        Node head=find(tree,"head");if(head==null)throw new AssertionError("Saiga head model part missing");
        Box headBox=all.stream().filter(b->b.node==head).findFirst().orElseThrow();
        try(InputStream stream=FaunaGeometryContractTest.class.getResourceAsStream("/assets/worldlogic_fauna/textures/entity/saiga.png")){
            if(stream==null)throw new AssertionError("Saiga eye texture missing");
            var image=ImageIO.read(stream);if(image==null)throw new AssertionError("Saiga eye texture unreadable");
            List<int[]> eyes=new ArrayList<>();
            for(int y=5;y<10;y++)for(int x=88;x<92;x++)if(image.getRGB(x,y)==0xff302a24)eyes.add(new int[]{x,y});
            if(eyes.size()!=2)throw new AssertionError("Saiga front eye UV pixels expected 2, got "+eyes.size());
            V outward=headBox.transform.axis(2).mul(-1).unit();
            for(int[] pixel:eyes){
                V local=new V(-2+(pixel[0]-88+.5),-2+(pixel[1]-5+.5),-3.01);
                V eye=headBox.transform.point(local);
                for(double distance=.02;distance<=8;distance+=.04){
                    V sample=eye.add(outward.mul(distance));
                    for(Box blocker:all)if(blocker.node!=head&&blocker.contains(sample))
                        throw new AssertionError("Saiga eye UV "+pixel[0]+","+pixel[1]+" occluded by "+blocker.node.name);
                }
            }
        }
    }
    private static void reset(ModelPart root){root.getAllParts().forEach(ModelPart::resetPose);}
    private static void applyGait(FaunaModel model,Map<String,ModelPart> rig,float phase)throws IllegalAccessException{
        float amplitude=STEP_AMPLITUDE.getFloat(model),tailSwing=TAIL_SWING.getFloat(model);float[] offsets=(float[])GAIT_OFFSETS.get(model);
        String[] legs={"left_front_leg","right_front_leg","left_hind_leg","right_hind_leg"},shins={"left_front_shin","right_front_shin","left_hind_shin","right_hind_shin"};
        for(int i=0;i<4;i++){float stride=(float)Math.cos(phase+offsets[i]);rig.get(legs[i]).xRot+=stride*amplitude;rig.get(shins[i]).xRot+=Math.max(0,-stride)*amplitude*.48f;}
        rig.get("tail").yRot+=(float)Math.cos(phase*.5f)*tailSwing;
    }
    private static void applyLook(Map<String,ModelPart> rig,float yaw,float pitch){
        ModelPart skull=rig.get("skull");skull.yRot+=(float)Math.toRadians(Math.max(-65,Math.min(65,yaw)));skull.xRot+=(float)Math.toRadians(Math.max(-35,Math.min(35,pitch)));
    }
    private static void applyClip(Map<String,ModelPart> rig,dev.minemods.worldlogic.api.WorldLogicAnimations.Clip clip,float tick){
        for(var track:clip.tracks()){ModelPart target=rig.get(track.bone());if(target==null)throw new AssertionError("Missing rig bone "+track.bone());
            var p=track.sample(tick);target.x+=p.x();target.y+=p.y();target.z+=p.z();target.xRot+=p.rx();target.yRot+=p.ry();target.zRot+=p.rz();
            target.xScale+=p.sx();target.yScale+=p.sy();target.zScale+=p.sz();
        }
    }
    private static List<Float> sampleTicks(dev.minemods.worldlogic.api.WorldLogicAnimations.Clip clip){
        TreeSet<Float> ticks=new TreeSet<>();ticks.add(0f);ticks.add((float)clip.lengthTicks());
        for(var track:clip.tracks())for(var frame:track.frames())ticks.add(frame.tick());
        List<Float> points=new ArrayList<>(ticks),out=new ArrayList<>(ticks);
        for(int i=1;i<points.size();i++)out.add((points.get(i-1)+points.get(i))*.5f);
        Collections.sort(out);return out;
    }
    private static void sampleClip(ModelPart root,Node tree,FaunaModel model,Map<String,ModelPart> rig,
                                   dev.minemods.worldlogic.api.WorldLogicAnimations.Clip clip,boolean resting,String context)throws Exception{
        float[] phases=resting?new float[]{0}:new float[]{0,(float)Math.PI/2,(float)Math.PI,(float)(Math.PI*1.5)};
        for(float tick:sampleTicks(clip))for(float phase:phases){reset(root);if(!resting)applyGait(model,rig,phase);applyClip(rig,clip,tick);verify(tree,context+"@"+tick+"/"+phase);}
    }
    public static void main(String[] args)throws Exception{
        verifySaigaEyeVisibility();
        for(var profile:FaunaSpecies.all()){
            ModelPart root=FaunaModel.createLayer(profile).bakeRoot();FaunaModel model=new FaunaModel(root,profile);Map<String,ModelPart> rig=model.animationRig();Node tree=tree(root,"root",null);
            for(int i=0;i<16;i++){reset(root);applyGait(model,rig,i*(float)Math.PI/8);verify(tree,profile.path()+"/native-gait-"+i);}
            for(float yaw:new float[]{-65,0,65})for(float pitch:new float[]{-35,0,35})for(float phase:new float[]{0,(float)Math.PI/2,(float)Math.PI,(float)(Math.PI*1.5)}){
                reset(root);applyGait(model,rig,phase);applyLook(rig,yaw,pitch);verify(tree,profile.path()+"/look-"+yaw+"-"+pitch);
            }
            for(var entry:FaunaRoutineClips.forSpecies(profile.path()).entrySet())
                sampleClip(root,tree,model,rig,entry.getValue(),entry.getKey()==Routine.REST,profile.path()+"/"+entry.getKey());
            Optional<dev.minemods.worldlogic.api.WorldLogicAnimations.Clip> attack=FaunaMotionClips.attack(profile.path());
            if(attack.isPresent())sampleClip(root,tree,model,rig,attack.get(),false,profile.path()+"/attack");
        }
        if(checkedPoses<1000)throw new AssertionError("animation sample coverage: "+checkedPoses);
        if(!VISIBLE_OVERLAYS.isEmpty()||!JOINT_GAPS.isEmpty())throw new AssertionError("geometry defects: visibleCoplanar="+VISIBLE_OVERLAYS.size()+" "+VISIBLE_OVERLAYS.entrySet().stream().map(e->e.getKey()+" axis="+e.getValue()).limit(120).toList()+"; jointGaps="+JOINT_GAPS.size()+" "+JOINT_GAPS.stream().limit(100).toList());
        System.out.println("FAUNA_GEOMETRY_CONTRACT_PASSED species=17 poses="+checkedPoses);
    }
}
