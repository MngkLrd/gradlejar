package dev.minemods.worldlogic.fauna.client;

import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import dev.minemods.worldlogic.fauna.animation.FaunaMotionClips;
import dev.minemods.worldlogic.fauna.animation.FaunaRoutineClips;
import dev.minemods.worldlogic.fauna.animation.FaunaRoutineClips.Routine;
import net.minecraft.client.model.geom.ModelPart;
import java.lang.reflect.Field;
import java.util.*;

/**
 * Bakes the actual 1.21.1 model layers and checks rendered cuboid surfaces
 * against the real native gait, routine clips and action clips.
 */
public final class FaunaGeometryContractTest {
    private static final Field CUBES=field(ModelPart.class,"cubes");
    private static final Field CHILDREN=field(ModelPart.class,"children");
    private static final Field CUBE_MIN_X=field(ModelPart.Cube.class,"minX");
    private static final Field CUBE_MIN_Y=field(ModelPart.Cube.class,"minY");
    private static final Field CUBE_MIN_Z=field(ModelPart.Cube.class,"minZ");
    private static final Field CUBE_MAX_X=field(ModelPart.Cube.class,"maxX");
    private static final Field CUBE_MAX_Y=field(ModelPart.Cube.class,"maxY");
    private static final Field CUBE_MAX_Z=field(ModelPart.Cube.class,"maxZ");
    private static final Field GAIT_OFFSETS=field(FaunaModel.class,"gaitOffsets");
    private static final Field STEP_AMPLITUDE=field(FaunaModel.class,"stepAmplitude");
    private static final Field TAIL_SWING=field(FaunaModel.class,"tailSwing");
    private static final double PLANE_EPS=0.0001, AREA_EPS=0.001, PROBE=0.002, JOINT_EPS=0.005;
    private static int checkedPoses;

    private FaunaGeometryContractTest(){}
    private static Field field(Class<?> owner,String name){
        try{Field f=owner.getDeclaredField(name);f.setAccessible(true);return f;}
        catch(ReflectiveOperationException e){throw new ExceptionInInitializerError(e);}
    }
    private static void require(boolean value,String message){if(!value)throw new AssertionError(message);}

    private record V(double x,double y,double z){
        V add(V b){return new V(x+b.x,y+b.y,z+b.z);}
        V sub(V b){return new V(x-b.x,y-b.y,z-b.z);}
        V mul(double s){return new V(x*s,y*s,z*s);}
        double dot(V b){return x*b.x+y*b.y+z*b.z;}
        V cross(V b){return new V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        double length(){return Math.sqrt(dot(this));}
        V unit(){double n=length();return n<1e-12?new V(0,0,0):mul(1/n);}
    }
    private record M(double[][] r,V t){
        V point(V p){return new V(
            t.x()+r[0][0]*p.x()+r[0][1]*p.y()+r[0][2]*p.z(),
            t.y()+r[1][0]*p.x()+r[1][1]*p.y()+r[1][2]*p.z(),
            t.z()+r[2][0]*p.x()+r[2][1]*p.y()+r[2][2]*p.z());}
        V axis(int i){return new V(r[0][i],r[1][i],r[2][i]);}
    }
    private static double[][] mul(double[][] a,double[][] b){
        double[][] c=new double[3][3];
        for(int i=0;i<3;i++)for(int j=0;j<3;j++)for(int k=0;k<3;k++)c[i][j]+=a[i][k]*b[k][j];
        return c;
    }
    private static double[][] rotation(float x,float y,float z){
        double cx=Math.cos(x),sx=Math.sin(x),cy=Math.cos(y),sy=Math.sin(y),cz=Math.cos(z),sz=Math.sin(z);
        double[][] rx={{1,0,0},{0,cx,-sx},{0,sx,cx}};
        double[][] ry={{cy,0,sy},{0,1,0},{-sy,0,cy}};
        double[][] rz={{cz,-sz,0},{sz,cz,0},{0,0,1}};
        return mul(mul(rz,ry),rx);
    }
    private static M compose(M parent,ModelPart part){
        double[][] r=rotation(part.xRot,part.yRot,part.zRot);
        double[][] s={{part.xScale,0,0},{0,part.yScale,0},{0,0,part.zScale}};
        r=mul(parent.r(),mul(r,s));
        V t=parent.point(new V(part.x,part.y,part.z));
        return new M(r,t);
    }

    private static final class Node{
        final String name;
        final ModelPart part;
        final Node parent;
        final List<Object> cubes;
        final List<Node> children=new ArrayList<>();
        Node(String name,ModelPart part,Node parent,List<Object> cubes){this.name=name;this.part=part;this.parent=parent;this.cubes=cubes;}
    }
    private static Node tree(ModelPart part,String name,Node parent) throws IllegalAccessException{
        @SuppressWarnings("unchecked") List<Object> cubes=(List<Object>)CUBES.get(part);
        Node node=new Node(name,part,parent,List.copyOf(cubes));
        @SuppressWarnings("unchecked") Map<String,ModelPart> children=(Map<String,ModelPart>)CHILDREN.get(part);
        for(var child:children.entrySet())node.children.add(tree(child.getValue(),child.getKey(),node));
        return node;
    }
    private static final class Box{
        final Node node;
        final V min,max,center;
        final M transform;
        final V[] axes=new V[3];
        final double[] half=new double[3];
        Box(Node node,Object cube,M transform) throws IllegalAccessException{
            this.node=node;this.transform=transform;
            min=new V(CUBE_MIN_X.getFloat(cube),CUBE_MIN_Y.getFloat(cube),CUBE_MIN_Z.getFloat(cube));
            max=new V(CUBE_MAX_X.getFloat(cube),CUBE_MAX_Y.getFloat(cube),CUBE_MAX_Z.getFloat(cube));
            V localCenter=min.add(max).mul(.5);
            center=transform.point(localCenter);
            double[] lo={min.x(),min.y(),min.z()},hi={max.x(),max.y(),max.z()};
            for(int i=0;i<3;i++){
                V column=transform.axis(i);
                double scale=column.length();
                axes[i]=column.unit();
                half[i]=(hi[i]-lo[i])*.5*scale;
            }
        }
        V point(double x,double y,double z){return transform.point(new V(x,y,z));}
        boolean contains(V p){
            V d=p.sub(center);
            for(int i=0;i<3;i++)if(Math.abs(d.dot(axes[i]))>=half[i]-1e-6)return false;
            return true;
        }
    }
    private record Face(Box box,String name,V[] vertices,V normal){}
    private static final int[][][] FACE_CORNERS={
        {{0,0,0},{0,1,0},{0,1,1},{0,0,1}},
        {{1,0,0},{1,0,1},{1,1,1},{1,1,0}},
        {{0,0,0},{0,0,1},{1,0,1},{1,0,0}},
        {{0,1,0},{1,1,0},{1,1,1},{0,1,1}},
        {{0,0,0},{1,0,0},{1,1,0},{0,1,0}},
        {{0,0,1},{0,1,1},{1,1,1},{1,0,1}}
    };
    private static final String[] FACE_NAMES={"x-","x+","y-","y+","z-","z+"};
    private static final int[] FACE_AXIS={0,0,1,1,2,2},FACE_SIGN={-1,1,-1,1,-1,1};
    private static List<Box> boxes(Node root) throws IllegalAccessException{
        List<Box> out=new ArrayList<>();collect(root,new M(new double[][]{{1,0,0},{0,1,0},{0,0,1}},new V(0,0,0)),out);return out;
    }
    private static void collect(Node node,M parent,List<Box> out) throws IllegalAccessException{
        M transform=compose(parent,node.part);
        for(Object cube:node.cubes)out.add(new Box(node,cube,transform));
        for(Node child:node.children)collect(child,transform,out);
    }
    private static List<Face> faces(List<Box> boxes){
        List<Face> out=new ArrayList<>();
        for(Box box:boxes)for(int f=0;f<6;f++){
            V[] p=new V[4];
            for(int i=0;i<4;i++){int[] c=FACE_CORNERS[f][i];p[i]=box.point(
                c[0]==0?box.min.x():box.max.x(),
                c[1]==0?box.min.y():box.max.y(),
                c[2]==0?box.min.z():box.max.z());}
            V normal=box.axes[FACE_AXIS[f]].mul(FACE_SIGN[f]);
            out.add(new Face(box,FACE_NAMES[f],p,normal));
        }
        return out;
    }
    private static double signedArea(List<V2> p){
        double a=0;for(int i=0;i<p.size();i++){V2 x=p.get(i),y=p.get((i+1)%p.size());a+=x.x*y.y-y.x*x.y;}return a*.5;
    }
    private record V2(double x,double y){}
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
    private static List<V2> project(V[] polygon,V origin,V u,V v){
        List<V2> out=new ArrayList<>(polygon.length);
        for(V p:polygon){V d=p.sub(origin);out.add(new V2(d.dot(u),d.dot(v)));}return out;
    }
    private static V lift(V origin,V u,V v,V2 p){return origin.add(u.mul(p.x)).add(v.mul(p.y));}
    private static boolean visible(Face face,V point,List<Box> boxes){
        V probe=point.add(face.normal().mul(PROBE));
        for(Box box:boxes)if(box!=face.box()&&box.contains(probe))return false;
        return true;
    }
    private static void noVisibleCoplanarOverlays(List<Box> boxes,String context){
        List<Face> faces=faces(boxes);
        for(int i=0;i<faces.size();i++)for(int j=i+1;j<faces.size();j++){
            Face a=faces.get(i),b=faces.get(j);
            if(a.box()==b.box()||a.normal().dot(b.normal())<.999999)continue;
            V origin=a.vertices()[0];
            if(Math.abs(a.normal().dot(b.vertices()[0].sub(origin)))>PLANE_EPS)continue;
            V u=a.vertices()[1].sub(origin).unit(),v=a.vertices()[3].sub(origin).unit();
            List<V2> overlap=clip(project(a.vertices(),origin,u,v),project(b.vertices(),origin,u,v));
            if(overlap.size()<3||Math.abs(signedArea(overlap))<AREA_EPS)continue;
            V2 center=new V2(overlap.stream().mapToDouble(V2::x).average().orElse(0),overlap.stream().mapToDouble(V2::y).average().orElse(0));
            List<V> samples=new ArrayList<>();samples.add(lift(origin,u,v,center));
            for(int k=0;k<overlap.size();k++){
                V2 p=overlap.get(k),q=overlap.get((k+1)%overlap.size());
                samples.add(lift(origin,u,v,new V2((p.x+q.x)*.5,(p.y+q.y)*.5)));
            }
            for(V point:samples)if(visible(a,point,boxes)&&visible(b,point,boxes))
                throw new AssertionError(context+": exposed coplanar faces "+a.box().node.name+"/"+a.name()+" and "+b.box().node.name+"/"+b.name());
        }
    }
    private static double penetration(Box a,Box b){
        V d=b.center.sub(a.center);List<V> axes=new ArrayList<>(15);
        axes.addAll(List.of(a.axes));axes.addAll(List.of(b.axes));
        for(V x:a.axes)for(V y:b.axes)axes.add(x.cross(y));
        double min=Double.POSITIVE_INFINITY;
        for(V axis:axes){double length=axis.length();if(length<1e-8)continue;V n=axis.mul(1/length);
            double ra=0,rb=0;for(int i=0;i<3;i++){ra+=a.half[i]*Math.abs(n.dot(a.axes[i]));rb+=b.half[i]*Math.abs(n.dot(b.axes[i]));}
            min=Math.min(min,ra+rb-Math.abs(d.dot(n)));
        }
        return min;
    }
    private static void noJointGaps(Node root,List<Box> boxes,String context){
        Map<Node,List<Box>> byNode=new IdentityHashMap<>();
        for(Box box:boxes)byNode.computeIfAbsent(box.node,k->new ArrayList<>()).add(box);
        for(var entry:byNode.entrySet()){
            Node node=entry.getKey();if(node.parent==null)continue;
            List<Box> ancestors=new ArrayList<>();
            for(Node p=node.parent;p!=null;p=p.parent)ancestors.addAll(byNode.getOrDefault(p,List.of()));
            if(ancestors.isEmpty())continue;
            for(Box child:entry.getValue()){
                double best=Double.NEGATIVE_INFINITY;
                for(Box ancestor:ancestors)best=Math.max(best,penetration(child,ancestor));
                if(best< -JOINT_EPS)throw new AssertionError(context+": joint gap at "+node.name+" ("+best+" px)");
            }
        }
    }
    private static void verify(Node root,String context) throws Exception{
        List<Box> boxes=boxes(root);
        noVisibleCoplanarOverlays(boxes,context);
        noJointGaps(root,boxes,context);
        checkedPoses++;
    }
    private static void reset(ModelPart root){root.getAllParts().forEach(ModelPart::resetPose);}
    private static void applyGait(FaunaModel model,Map<String,ModelPart> rig,float phase) throws IllegalAccessException{
        float amplitude=STEP_AMPLITUDE.getFloat(model),tailSwing=TAIL_SWING.getFloat(model);
        float[] offsets=(float[])GAIT_OFFSETS.get(model);
        String[] legs={"left_front_leg","right_front_leg","left_hind_leg","right_hind_leg"};
        String[] shins={"left_front_shin","right_front_shin","left_hind_shin","right_hind_shin"};
        for(int i=0;i<4;i++){
            float stride=(float)Math.cos(phase+offsets[i]);
            rig.get(legs[i]).xRot+=stride*amplitude;
            rig.get(shins[i]).xRot+=Math.max(0,-stride)*amplitude*.48f;
        }
        rig.get("tail").yRot+=(float)Math.cos(phase*.5f)*tailSwing;
    }
    private static void applyLook(Map<String,ModelPart> rig,float yaw,float pitch){
        ModelPart skull=rig.get("skull");
        skull.yRot+=(float)Math.toRadians(Math.max(-65,Math.min(65,yaw)));
        skull.xRot+=(float)Math.toRadians(Math.max(-35,Math.min(35,pitch)));
    }
    private static void applyClip(FaunaModel model,Map<String,ModelPart> rig,
                                  dev.minemods.worldlogic.api.WorldLogicAnimations.Clip clip,float tick){
        for(var track:clip.tracks()){
            ModelPart target=rig.get(track.bone());
            if(target==null)throw new AssertionError("Missing rig bone "+track.bone());
            var p=track.sample(tick);
            target.x+=p.x();target.y+=p.y();target.z+=p.z();
            target.xRot+=p.rx();target.yRot+=p.ry();target.zRot+=p.rz();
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
                                   dev.minemods.worldlogic.api.WorldLogicAnimations.Clip clip,boolean resting,
                                   String context) throws Exception{
        float[] phases=resting?new float[]{0}:new float[]{0,(float)Math.PI/2,(float)Math.PI,(float)(Math.PI*1.5)};
        for(float tick:sampleTicks(clip))for(float phase:phases){
            reset(root);if(!resting)applyGait(model,rig,phase);
            applyClip(model,rig,clip,tick);verify(tree,context+"@"+tick+"/"+phase);
        }
    }
    public static void main(String[] args) throws Exception{
        for(var profile:FaunaSpecies.all()){
            ModelPart root=FaunaModel.createLayer(profile).bakeRoot();
            FaunaModel model=new FaunaModel(root,profile);
            Map<String,ModelPart> rig=model.animationRig();
            Node tree=tree(root,"root",null);
            for(int i=0;i<16;i++){
                reset(root);applyGait(model,rig,i*(float)Math.PI/8);
                verify(tree,profile.path()+"/native-gait-"+i);
            }
            for(float yaw:new float[]{-65,0,65})for(float pitch:new float[]{-35,0,35})
                for(float phase:new float[]{0,(float)Math.PI/2,(float)Math.PI,(float)(Math.PI*1.5)}){
                    reset(root);applyGait(model,rig,phase);applyLook(rig,yaw,pitch);
                    verify(tree,profile.path()+"/look-"+yaw+"-"+pitch);
                }
            for(var entry:FaunaRoutineClips.forSpecies(profile.path()).entrySet())
                sampleClip(root,tree,model,rig,entry.getValue(),entry.getKey()==Routine.REST,profile.path()+"/"+entry.getKey());
            FaunaMotionClips.attack(profile.path()).ifPresent(clip->{
                try{sampleClip(root,tree,model,rig,clip,false,profile.path()+"/attack");}
                catch(Exception e){throw new RuntimeException(e);}
            });
        }
        require(checkedPoses>1000,"animation sample coverage");
        System.out.println("FAUNA_GEOMETRY_CONTRACT_PASSED species=17 poses="+checkedPoses);
    }
}
