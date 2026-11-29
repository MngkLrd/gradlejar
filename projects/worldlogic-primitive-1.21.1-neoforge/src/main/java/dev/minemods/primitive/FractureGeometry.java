package dev.minemods.primitive;

import java.util.*;

/** Deterministic bounded convex solid. Coordinates are normalized game geometry, not SI fracture mechanics. */
public final class FractureGeometry {
    private FractureGeometry(){}
    public static final int Q=4096, MAX_CUTS=20, MAX_CRACKS=8;
    public record V(double x,double y,double z){
        public V add(V b){return new V(x+b.x,y+b.y,z+b.z);}
        public V sub(V b){return new V(x-b.x,y-b.y,z-b.z);}
        public V mul(double k){return new V(x*k,y*k,z*k);}
        public double dot(V b){return x*b.x+y*b.y+z*b.z;}
        public V cross(V b){return new V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
        public double len(){return Math.sqrt(dot(this));}
        public V unit(){double l=len();return l<1e-9?new V(0,0,0):mul(1/l);}
        public boolean finite(){return Double.isFinite(x)&&Double.isFinite(y)&&Double.isFinite(z);}
    }
    public record Plane(int x,int y,int z,int d){
        public Plane{
            if(Math.abs((long)x)>Q||Math.abs((long)y)>Q||Math.abs((long)z)>Q||Math.abs((long)d)>2L*Q||new V(x,y,z).len()<Q*.98||new V(x,y,z).len()>Q*1.02)throw new IllegalArgumentException("plane");
        }
        public V n(){return new V(x/(double)Q,y/(double)Q,z/(double)Q);}
        public double offset(){return d/(double)Q;}
        public static Plane of(V n,double d){n=n.unit();return new Plane((int)Math.round(n.x*Q),(int)Math.round(n.y*Q),(int)Math.round(n.z*Q),(int)Math.round(d*Q));}
    }
    public record Face(int plane,V normal,List<V> vertices){
        public Face{vertices=List.copyOf(vertices);}
        public V center(){V p=new V(0,0,0);for(V v:vertices)p=p.add(v);return p.mul(1d/vertices.size());}
    }
    public record Crack(Plane plane,int x,int y,int z,int severity){
        public Crack{Objects.requireNonNull(plane);if(Math.abs((long)x)>Q||Math.abs((long)y)>Q||Math.abs((long)z)>Q||severity<1||severity>1000)throw new IllegalArgumentException("crack bounds");}
        public V anchor(){return new V(x/(double)Q,y/(double)Q,z/(double)Q);}
        public double radius(){return .16+.56*Math.sqrt(severity/1000d);}
        static Crack of(Plane plane,V p,int severity){return new Crack(plane,(int)Math.round(p.x*Q),(int)Math.round(p.y*Q),(int)Math.round(p.z*Q),severity);}
    }
    public record Shape(int seed,List<Plane> cuts,int damage,int revision,List<Crack> cracks){
        public Shape(int seed,List<Plane> cuts,int damage,int revision){this(seed,cuts,damage,revision,List.of());}
        public Shape{cuts=List.copyOf(cuts);cracks=List.copyOf(cracks);if(cuts.size()>MAX_CUTS||cracks.size()>MAX_CRACKS||damage<0||damage>1000||revision<0||revision>128||revision<cuts.size()||revision<cracks.size())throw new IllegalArgumentException("shape bounds");}
    }
    public record Segment(int face,V a,V b,int severity){}
    public record Preview(Plane cut,double edgeSupport,double localDamage,int predictedDamage,boolean glance){}
    public record Mesh(List<Face> faces,double volume,V centroid,V min,V max){
        public Mesh{faces=List.copyOf(faces);}
        public List<V> vertices(){return faces.stream().flatMap(f->f.vertices.stream()).toList();}
    }
    public enum Result { GLANCE, CHIP, CRACK, SHATTER, LIMIT }
    public record Hit(Shape shape,Result result,double lostVolume){}
    public enum ToolKind { PICKAXE, SWORD, AXE, HOE;
        public String id(){return name().toLowerCase(Locale.ROOT);}
    }
    public record ToolQuality(ToolKind kind,double edge,double section,double integrity,double balance,double mounting,double remaining,double suitability,double speed,int durability,double attackDamage,double attackSpeed,boolean usable){}
    public record Quality(double sharpness,double thickness,double integrity,double balance,double mounting,double remaining,double suitability,double speed,int durability,boolean usable){}
    public static Shape fresh(int seed){return new Shape(seed,List.of(),0,0);}
    public static List<Plane> planes(Shape s){
        var p=new ArrayList<Plane>();
        for(int axis=0;axis<3;axis++)for(int sign:new int[]{-1,1}){
            V n=axis==0?new V(sign,0,0):axis==1?new V(0,sign,0):new V(0,0,sign);
            p.add(Plane.of(n,axis==0?.86:axis==1?.51:.43));
        }
        var random=new Random(s.seed);
        for(int x:new int[]{-1,1})for(int y:new int[]{-1,1})for(int z:new int[]{-1,1}){
            V n=new V(x*.72,y*.94,z).unit();p.add(Plane.of(n,.72+random.nextDouble()*.12));
        }
        p.addAll(s.cuts);return List.copyOf(p);
    }
    private static List<V> clip(List<V> polygon,Plane plane){
        var out=new ArrayList<V>();if(polygon.isEmpty())return out;
        V a=polygon.getLast();double da=plane.n().dot(a)-plane.offset();
        for(V b:polygon){double db=plane.n().dot(b)-plane.offset();
            if((da<=1e-8)!=(db<=1e-8))out.add(a.add(b.sub(a).mul(da/(da-db))));
            if(db<=1e-8)out.add(b);a=b;da=db;
        }
        var distinct=new ArrayList<V>();for(V v:out)if(distinct.stream().noneMatch(u->u.sub(v).len()<1e-7))distinct.add(v);
        return distinct;
    }
    private record MeshKey(int seed,List<Plane> cuts){}
    private static final Map<MeshKey,Mesh> MESH_CACHE=new LinkedHashMap<>(32,.75f,true);
    private static final Map<Shape,Quality> QUALITY_CACHE=new LinkedHashMap<>(32,.75f,true);
    public static Mesh mesh(Shape s){
        var key=new MeshKey(s.seed(),s.cuts());
        synchronized(MESH_CACHE){var hit=MESH_CACHE.get(key);if(hit!=null)return hit;}
        var computed=computeMesh(s);
        synchronized(MESH_CACHE){MESH_CACHE.put(key,computed);if(MESH_CACHE.size()>256)MESH_CACHE.remove(MESH_CACHE.keySet().iterator().next());}
        return computed;
    }
    private static Mesh computeMesh(Shape s){
        List<Plane> p=planes(s);var faces=new ArrayList<Face>();var unique=new ArrayList<V>();
        for(int i=0;i<p.size();i++){
            Plane f=p.get(i);if(p.subList(0,i).contains(f))continue;V n=f.n().unit();double offset=f.offset()/f.n().len();
            V u=n.cross(Math.abs(n.y)<.8?new V(0,1,0):new V(1,0,0)).unit(),v=n.cross(u).unit(),c=n.mul(offset);
            List<V> poly=new ArrayList<>(List.of(c.sub(u.mul(3)).sub(v.mul(3)),c.add(u.mul(3)).sub(v.mul(3)),c.add(u.mul(3)).add(v.mul(3)),c.sub(u.mul(3)).add(v.mul(3))));
            for(int j=0;j<p.size()&&poly.size()>=3;j++)if(j!=i)poly=clip(poly,p.get(j));
            if(poly.size()<3)continue;
            double area=0;for(int j=1;j+1<poly.size();j++)area+=poly.get(j).sub(poly.getFirst()).cross(poly.get(j+1).sub(poly.getFirst())).len()/2;
            if(area<1e-7)continue;
            faces.add(new Face(i,n,poly));
            for(V point:poly)if(unique.stream().noneMatch(q->q.sub(point).len()<1e-6))unique.add(point);
        }
        if(unique.size()<4)return new Mesh(List.of(),0,new V(0,0,0),new V(0,0,0),new V(0,0,0));
        V center=new V(0,0,0);for(V v:unique)center=center.add(v);center=center.mul(1d/unique.size());
        double volume=0;V moment=new V(0,0,0);
        for(Face f:faces){V a=f.vertices.getFirst();for(int j=1;j+1<f.vertices.size();j++){
            V b=f.vertices.get(j),c=f.vertices.get(j+1);
            double t=Math.abs(a.sub(center).dot(b.sub(center).cross(c.sub(center))))/6;
            volume+=t;moment=moment.add(center.add(a).add(b).add(c).mul(t/4));
        }}
        V min=new V(unique.stream().mapToDouble(V::x).min().orElse(0),unique.stream().mapToDouble(V::y).min().orElse(0),unique.stream().mapToDouble(V::z).min().orElse(0));
        V max=new V(unique.stream().mapToDouble(V::x).max().orElse(0),unique.stream().mapToDouble(V::y).max().orElse(0),unique.stream().mapToDouble(V::z).max().orElse(0));
        return new Mesh(faces,volume,volume>1e-8?moment.mul(1/volume):center,min,max);
    }
    public static boolean validTarget(Shape s,int face,V point){
        if(!point.finite())return false;
        var p=planes(s);if(face<0||face>=p.size())return false;
        if(mesh(s).faces.stream().noneMatch(f->f.plane==face))return false;
        return Math.abs(p.get(face).n().dot(point)-p.get(face).offset())<.025&&p.stream().allMatch(f->f.n().dot(point)<=f.offset()+.025);
    }
    private static double clamp(double d){return Math.max(0,Math.min(1,d));}
    private static V tangent(V n){
        V a=new V(1,0,0).sub(n.mul(n.x));return (a.len()<.1?new V(0,1,0).sub(n.mul(n.y)):a).unit();
    }
    private static int legacyDirection(Shape s,int face,V point){
        if(!validTarget(s,face,point))throw new IllegalArgumentException("invalid strike");
        return point.sub(mesh(s).centroid).dot(tangent(planes(s).get(face).n().unit()))<0?180:0;
    }
    public static double edgeSupport(Shape s,int face,V point){
        Face f=mesh(s).faces.stream().filter(a->a.plane==face).findFirst().orElseThrow();
        double edge=Double.POSITIVE_INFINITY;
        for(int i=0;i<f.vertices.size();i++){
            V a=f.vertices.get(i),b=f.vertices.get((i+1)%f.vertices.size()),d=b.sub(a);
            double t=clamp(point.sub(a).dot(d)/Math.max(1e-12,d.dot(d)));
            edge=Math.min(edge,point.sub(a.add(d.mul(t))).len());
        }
        // An edge offers a free surface; striking deep in the face stores more damaging stress.
        return clamp(edge/.30);
    }
    public static double localDamage(Shape s,V point){
        double worst=0;
        for(Crack c:s.cracks){
            double distance=point.sub(c.anchor()).len();
            double influence=clamp(1-distance/(c.radius()+.10));
            worst=Math.max(worst,influence*c.severity/1000d);
        }
        return worst;
    }
    /** Pure impact plan shared by rendering and server; normalized game coefficients, not a fracture-toughness law. */
    public static Preview preview(Shape s,int face,V point,double force,double angle,int azimuth,double energyFactor){
        if(!Double.isFinite(force)||!Double.isFinite(angle)||!Double.isFinite(energyFactor)||force<0||force>1||angle<0||angle>85||azimuth<0||azimuth>=360||energyFactor<=0||!validTarget(s,face,point))throw new IllegalArgumentException("invalid strike");
        var n=planes(s).get(face).n().unit();V u=tangent(n),v=n.cross(u).unit();
        double rad=Math.toRadians(azimuth),incl=Math.toRadians(angle);
        V along=u.mul(Math.cos(rad)).add(v.mul(Math.sin(rad)));
        V cutNormal=n.mul(Math.cos(incl)).add(along.mul(Math.sin(incl))).unit();
        double drive=force*Math.min(2,energyFactor),efficiency=clamp(1-Math.abs(angle-42)/55),support=edgeSupport(s,face,point),local=localDamage(s,point);
        double depth=.025+Math.min(.62,drive*drive*(.11+.30*efficiency)*(1-.20*support+.30*local));
        int extra=(int)Math.round(6+160*Math.pow(Math.max(0,drive-.55),2)+90*drive*(1-efficiency)+65*drive*support+95*drive*local);
        boolean glance=drive<.13||efficiency<.12&&drive<.55;
        return new Preview(Plane.of(cutNormal,cutNormal.dot(point)-depth),support,local,glance?0:extra,glance);
    }
    public static Hit strike(Shape s,int face,V point,double force,double angle,double energyFactor){
        return strikeDirected(s,face,point,force,angle,legacyDirection(s,face,point),energyFactor);
    }
    public static Hit strikeDirected(Shape s,int face,V point,double force,double angle,int azimuth,double energyFactor){
        Preview plan=preview(s,face,point,force,angle,azimuth,energyFactor);
        if(s.damage>=1000)return new Hit(s,Result.SHATTER,0);
        if(s.revision>=128||s.cuts.size()>=MAX_CUTS)return new Hit(s,Result.LIMIT,0);
        if(plan.glance)return new Hit(new Shape(s.seed,s.cuts,s.damage,s.revision+1,s.cracks),Result.GLANCE,0);
        Mesh before=mesh(s);var cuts=new ArrayList<>(s.cuts);cuts.add(plan.cut);
        Shape provisional=new Shape(s.seed,cuts,Math.min(1000,s.damage+plan.predictedDamage),s.revision+1,s.cracks);
        double after=mesh(provisional).volume,loss=Math.max(0,before.volume-after),relative=loss/Math.max(1e-8,before.volume);
        int extra=plan.predictedDamage+(int)Math.round(Math.max(0,relative-.22)*470);
        int damage=Math.min(1000,s.damage+extra);
        List<Crack> cracks=extra>=48?addCrack(s,point,plan.cut,extra):s.cracks;
        if(relative>.72||after<mesh(fresh(s.seed)).volume*.17||damage>=1000)return new Hit(new Shape(s.seed,cuts,1000,s.revision+1,cracks),Result.SHATTER,before.volume);
        if(loss<1e-5)return new Hit(new Shape(s.seed,s.cuts,damage,s.revision+1,cracks),extra>=48?Result.CRACK:Result.GLANCE,0);
        return new Hit(new Shape(s.seed,cuts,damage,s.revision+1,cracks),extra>=48||relative>.33?Result.CRACK:Result.CHIP,loss);
    }
    private static List<Crack> addCrack(Shape s,V point,Plane cut,int extra){
        var cracks=new ArrayList<>(s.cracks);
        // Crack plane meets the contact area; retain its position independently of the removed facet.
        V n=cut.n().unit();
        // Locate the crack at the retained side of the newly exposed cut; a parallel plane
        // in the removed chip would make every strong impact mark disappear immediately.
        V inside=point.sub(n.mul(Math.max(.025,n.dot(point)-cut.offset()/cut.n().len())));
        V crackNormal=tangent(n);
        Plane crackPlane=Plane.of(crackNormal,crackNormal.dot(inside));
        int nearest=-1;double dist=.28;
        for(int i=0;i<cracks.size();i++){double d=cracks.get(i).anchor().sub(point).len();if(d<dist){dist=d;nearest=i;}}
        if(nearest>=0){var c=cracks.get(nearest);cracks.set(nearest,new Crack(c.plane,c.x,c.y,c.z,Math.min(1000,c.severity+extra*3)));}
        else{
            var c=Crack.of(crackPlane,inside,Math.min(1000,extra*4));
            if(cracks.size()<MAX_CRACKS)cracks.add(c);
            else{int weakest=0;for(int i=1;i<cracks.size();i++)if(cracks.get(i).severity<cracks.get(weakest).severity)weakest=i;if(c.severity>cracks.get(weakest).severity)cracks.set(weakest,c);}
        }
        return List.copyOf(cracks);
    }
    /** Visible portion of an infinite clipping plane intersected with each exposed polygon and localized crack radius. */
    public static List<Segment> crackSegments(Shape s){
        var lines=new ArrayList<Segment>();
        for(var f:mesh(s).faces)for(var crack:s.cracks){
            var points=new ArrayList<V>();Plane p=crack.plane;
            for(int i=0;i<f.vertices.size();i++){
                V a=f.vertices.get(i),b=f.vertices.get((i+1)%f.vertices.size());
                double da=p.n().dot(a)-p.offset(),db=p.n().dot(b)-p.offset();
                if(Math.abs(da)<1e-7)points.add(a);
                if(da*db< -1e-12)points.add(a.add(b.sub(a).mul(da/(da-db))));
            }
            if(points.size()<2)continue;
            V a=points.getFirst(),b=a;double best=0;
            for(V x:points)for(V y:points){double d=x.sub(y).len();if(d>best){best=d;a=x;b=y;}}
            if(best<1e-5)continue;
            V d=b.sub(a),from=a.sub(crack.anchor());double A=d.dot(d),B=2*from.dot(d),C=from.dot(from)-crack.radius()*crack.radius(),disc=B*B-4*A*C;
            if(disc<=0)continue;
            double lo=Math.max(0,(-B-Math.sqrt(disc))/(2*A)),hi=Math.min(1,(-B+Math.sqrt(disc))/(2*A));
            if(hi-lo>.001)lines.add(new Segment(f.plane,a.add(d.mul(lo)),a.add(d.mul(hi)),crack.severity));
        }
        return List.copyOf(lines);
    }
    /** Surface section removed by the predicted cut, useful for previews without recomputing a full mesh. */
    public static List<V> predictedRemoval(Face face,Preview plan){
        if(plan.glance)return List.of();
        Plane p=plan.cut;return List.copyOf(clip(face.vertices,new Plane(-p.x,-p.y,-p.z,-p.d)));
    }
    /** Number of standard usable flakes recovered from removed mass; each costs 0.6 flint equivalents. Dust is discarded. */
    public static int recoverableFlakes(Shape before,Hit hit){
        if(hit.result==Result.GLANCE||hit.result==Result.LIMIT)return 0;
        double fraction=hit.lostVolume/Math.max(1e-8,mesh(fresh(before.seed)).volume);
        int count=Math.max(0,Math.min(3,(int)Math.floor(2*fraction/.60+1e-9)));
        return hit.result==Result.SHATTER?Math.min(1,count):count;
    }
    private static double widthAt(Mesh m,double x,boolean zAxis){
        var values=new ArrayList<Double>();
        for(Face f:m.faces)for(int i=0;i<f.vertices.size();i++){
            V a=f.vertices.get(i),b=f.vertices.get((i+1)%f.vertices.size());
            if(Math.abs(a.x-x)<1e-7)values.add(zAxis?a.z:a.y);
            if((a.x<x&&b.x>x)||(a.x>x&&b.x<x)){V q=a.add(b.sub(a).mul((x-a.x)/(b.x-a.x)));values.add(zAxis?q.z:q.y);}
        }
        if(values.size()<2)return 0;return values.stream().mapToDouble(d->d).max().orElse(0)-values.stream().mapToDouble(d->d).min().orElse(0);
    }
    /** Functional shape scoring: neither an exact target silhouette nor a single universal quality multiplier. */
    public static Quality quality(Shape s){
        synchronized(QUALITY_CACHE){var hit=QUALITY_CACHE.get(s);if(hit!=null)return hit;}
        var computed=computeQuality(s);
        synchronized(QUALITY_CACHE){QUALITY_CACHE.put(s,computed);if(QUALITY_CACHE.size()>256)QUALITY_CACHE.remove(QUALITY_CACHE.keySet().iterator().next());}
        return computed;
    }
    private record ToolKey(Shape shape,ToolKind kind){}
    private static final Map<ToolKey,ToolQuality> TOOL_CACHE=new LinkedHashMap<>(32,.75f,true);
    public static ToolQuality evaluate(Shape s,ToolKind kind){
        Objects.requireNonNull(kind);
        var key=new ToolKey(s,kind);
        synchronized(TOOL_CACHE){var hit=TOOL_CACHE.get(key);if(hit!=null)return hit;}
        var value=computeTool(s,kind);
        synchronized(TOOL_CACHE){TOOL_CACHE.put(key,value);if(TOOL_CACHE.size()>256)TOOL_CACHE.remove(TOOL_CACHE.keySet().iterator().next());}
        return value;
    }
    private static ToolQuality computeTool(Shape s,ToolKind kind){
        var q=quality(s);
        if(kind==ToolKind.PICKAXE)return new ToolQuality(kind,q.sharpness,q.thickness,q.integrity,q.balance,q.mounting,q.remaining,q.suitability,q.speed,q.durability,1,-2.8,q.usable);
        Mesh m=mesh(s);double length=m.max.x-m.min.x;
        double edgeX=m.min.x+length*.82,midX=m.min.x+length*.58;
        double edgeY=widthAt(m,edgeX,false),edgeZ=widthAt(m,edgeX,true);
        double midY=widthAt(m,midX,false),midZ=widthAt(m,midX,true);
        double flat=clamp(1-Math.min(midY,midZ)/Math.max(.001,Math.max(midY,midZ)));
        double taper=clamp(1-Math.min(edgeY,edgeZ)/Math.max(.10,Math.min(midY,midZ)));
        double headWidth=clamp(edgeY/.80),headMass=clamp(q.remaining/.75);
        double mountX=kind==ToolKind.SWORD?m.min.x+length*.19:0;
        double mount=clamp(Math.min(widthAt(m,mountX,false),widthAt(m,mountX,true))/.34);
        double balance=kind==ToolKind.SWORD?clamp(1-Math.abs(m.centroid.x-(m.min.x+length*.39))/Math.max(.1,length*.6)):q.balance;
        double edge,section,suitability,speed,attack,attackSpeed;int durability;boolean geometry;
        switch(kind){
            case SWORD -> {
                edge=clamp(.65*flat+.35*taper);section=clamp(Math.min(midY,midZ)/.47);
                suitability=clamp(.36*edge+.24*clamp(length/1.45)+.20*mount+.20*balance);
                speed=1;attack=2.2+2.0*edge*balance*q.integrity;attackSpeed=-2.7+.45*balance;
                durability=(int)Math.round(65*q.remaining*(.35+.65*section)*q.integrity*q.integrity*(1-.18*edge));
                geometry=length>=.95&&edge>=.20&&mount>=.32&&section>=.18;
            }
            case AXE -> {
                edge=clamp(.50*flat+.20*taper+.30*headWidth);section=clamp(Math.min(midY,midZ)/.55);
                suitability=clamp(.30*edge+.25*headWidth+.20*headMass+.25*mount);
                speed=.85+3.1*edge*(.55+.45*headMass)*(.55+.45*balance)*q.integrity;
                attack=3.0+2.6*headMass*edge*q.integrity;attackSpeed=-3.3+.35*balance;
                durability=(int)Math.round(80*q.remaining*(.35+.65*section)*q.integrity*q.integrity);
                geometry=length>=.70&&headWidth>=.30&&edge>=.22&&mount>=.36&&section>=.25;
            }
            case HOE -> {
                edge=clamp(.62*headWidth+.38*flat);section=clamp(Math.min(midY,midZ)/.50);
                suitability=clamp(.42*edge+.22*mount+.20*balance+.16*section);
                speed=.75+2.6*edge*(.55+.45*balance)*q.integrity;attack=0;attackSpeed=-2.5+.45*balance;
                durability=(int)Math.round(70*q.remaining*(.32+.68*section)*q.integrity*q.integrity);
                geometry=length>=.70&&headWidth>=.38&&flat>=.12&&mount>=.32&&section>=.20;
            }
            default -> throw new IllegalStateException("unknown tool");
        }
        boolean usable=geometry&&s.cuts.size()>=2&&q.remaining>=.23&&q.integrity>=.30;
        return new ToolQuality(kind,edge,section,q.integrity,balance,mount,q.remaining,suitability*q.integrity,speed,Math.max(1,durability),attack,attackSpeed,usable);
    }
    private static Quality computeQuality(Shape s){
        Mesh m=mesh(s);double remaining=clamp(m.volume/mesh(fresh(s.seed)).volume),integrity=1-s.damage/1000d;
        double length=m.max.x-m.min.x;double mid=(m.min.x+m.max.x)/2;
        double thick=1;
        for(double sample:new double[]{.36,.44,.5,.56,.64}){
            double x=m.min.x+length*sample;
            thick=Math.min(thick,clamp(Math.min(widthAt(m,x,true)/.86,widthAt(m,x,false)/1.02)));
        }
        double tip=Math.min(Math.min(widthAt(m,m.min.x+length*.12,true),widthAt(m,m.min.x+length*.12,false)),Math.min(widthAt(m,m.max.x-length*.12,true),widthAt(m,m.max.x-length*.12,false)));
        double sharp=clamp(1-tip/Math.max(.15,length*.55));
        double balance=clamp(1-Math.abs(m.centroid.x)/Math.max(.1,length*.45)-.35*Math.abs(m.centroid.z)/.43);
        double mount=clamp(Math.min(widthAt(m,0,true),widthAt(m,0,false))/.43)*clamp(length/1.1);
        double suitability=clamp(.36*sharp+.25*mount+.18*balance+.21*integrity);
        boolean usable=s.cuts.size()>=2&&remaining>=.23&&integrity>=.30&&mount>=.37&&sharp>=.27&&length>=.75;
        double speed=.7+3.1*sharp*(.55+.45*balance)*(.5+.5*integrity)*(.7+.3*mount);
        int durability=Math.max(1,(int)Math.round(68*remaining*(.25+.75*thick)*integrity*integrity*(1-.35*sharp)*(.6+.4*mount)));
        return new Quality(sharp,thick,integrity,balance,mount,remaining,suitability,speed,durability,usable);
    }
}
