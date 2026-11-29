package dev.minemods.primitive;
import java.util.*;
/** Same pure geometry used by server, item data and client models. */
public final class FractureVerification {
    private static void check(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    public static void run(){
        int usable=0,broken=0,chips=0,glances=0;Set<Integer> durability=new HashSet<>();Set<Long> speeds=new HashSet<>();
        for(int seed=0;seed<24;seed++){
            var s=FractureGeometry.fresh(seed);double original=FractureGeometry.mesh(s).volume();check(original>0,"empty starting solid");
            var random=new Random(seed*31L+7);
            for(int n=0;n<20;n++){
                var m=FractureGeometry.mesh(s);if(m.faces().isEmpty())break;
                var f=m.faces().get(random.nextInt(m.faces().size()));var point=f.center();
                var result=FractureGeometry.strike(s,f.plane(),point,.25+random.nextDouble()*.65,20+random.nextInt(50),1);
                var next=result.shape();double volume=FractureGeometry.mesh(next).volume();
                check(volume<=m.volume()+1e-6,"material created");check(next.damage()>=s.damage(),"damage healed");
                if(result.result()==FractureGeometry.Result.CHIP)chips++;
                if(result.result()==FractureGeometry.Result.SHATTER){broken++;break;}
                var q=FractureGeometry.quality(next);check(q.speed()>0&&q.durability()>0&&q.remaining()<=1,"invalid quality");
                if(q.usable()){usable++;durability.add(q.durability());speeds.add(Math.round(q.speed()*1000));}
                s=next;
            }
            var fresh=FractureGeometry.fresh(seed);var f=FractureGeometry.mesh(fresh).faces().getFirst();
            if(FractureGeometry.strike(fresh,f.plane(),f.center(),.03,42,1).result()==FractureGeometry.Result.GLANCE)glances++;
            var b=fresh;
            for(int i=0;i<20;i++){var m=FractureGeometry.mesh(b);if(m.faces().isEmpty())break;var h=m.faces().getFirst();var r=FractureGeometry.strike(b,h.plane(),h.center(),1,75,1.6);if(r.result()==FractureGeometry.Result.SHATTER){broken++;break;}b=r.shape();}
        }
        check(chips>0&&usable>0&&broken>0&&glances==24&&durability.size()>1&&speeds.size()>1,"missing meaningful outcomes "+chips+"/"+usable+"/"+broken);
        boolean invalid=false;try{FractureGeometry.strike(FractureGeometry.fresh(0),999,new FractureGeometry.V(0,0,0),.5,45,1);}catch(IllegalArgumentException expected){invalid=true;}
        check(invalid,"invalid target accepted");
        directedChecks();
        toolChecks();
        System.out.println("Primitive geometry verification PASS chips="+chips+" usable="+usable+" broken="+broken+" durabilityVariants="+durability.size());
    }
    public static void directedChecks(){
        var s=FractureGeometry.fresh(17);var f=FractureGeometry.mesh(s).faces().getFirst();var point=f.center();
        var a=FractureGeometry.preview(s,f.plane(),point,.65,42,0,1);
        var b=FractureGeometry.preview(s,f.plane(),point,.65,42,90,1);
        check(!a.cut().equals(b.cut()),"azimuth did not alter plane");
        var x=FractureGeometry.strikeDirected(s,f.plane(),point,.65,42,0,1);
        var y=FractureGeometry.strikeDirected(s,f.plane(),point,.65,42,90,1);
        check(!x.shape().cuts().equals(y.shape().cuts()),"azimuth did not alter solid");
        check(x.shape().cuts().contains(a.cut()),"preview differs from actual");
        var removed=FractureGeometry.predictedRemoval(f,a);double removedArea=0;
        for(int i=1;i+1<removed.size();i++)removedArea+=removed.get(i).sub(removed.get(0)).cross(removed.get(i+1).sub(removed.get(0))).len()/2;
        check(removed.size()>=3&&removedArea>1e-6&&removed.stream().allMatch(v->v.finite()),"predicted removal preview missing");
        var low=FractureGeometry.preview(s,f.plane(),point,.3,42,0,1);
        var high=FractureGeometry.preview(s,f.plane(),point,.95,42,0,1);
        check(high.predictedDamage()>low.predictedDamage(),"force damage relation");
        check(FractureGeometry.edgeSupport(s,f.plane(),f.vertices().getFirst())<FractureGeometry.edgeSupport(s,f.plane(),point),"edge support");
        var damaged=new FractureGeometry.Shape(s.seed(),s.cuts(),180,1,List.of(FractureGeometry.Crack.of(a.cut(),point,600)));
        check(FractureGeometry.localDamage(damaged,point)>.5,"local crack stress missing");
        check(FractureGeometry.preview(damaged,f.plane(),point,.65,42,0,1).predictedDamage()>a.predictedDamage(),"crack does not amplify later stress");
        check(FractureGeometry.quality(damaged).durability()<FractureGeometry.quality(s).durability(),"damage did not reduce durability");
        var original=FractureGeometry.mesh(s).volume();
        for(var h:List.of(x,y,FractureGeometry.strikeDirected(s,f.plane(),point,1,75,0,1.6))){
            check(FractureGeometry.recoverableFlakes(s,h)*.60<=2*h.lostVolume()/original+1e-8,"salvage creates mass");
            for(var segment:FractureGeometry.crackSegments(h.shape())){
                check(segment.a().finite()&&segment.b().finite()&&segment.a().sub(segment.b()).len()>0,"invalid crack line");
                check(FractureGeometry.validTarget(h.shape(),segment.face(),segment.a()),"crack not on surface");
            }
        }
        var perpendicular=FractureGeometry.Plane.of(new FractureGeometry.V(0,0,1),point.z());
        var visible=new FractureGeometry.Shape(s.seed(),s.cuts(),180,1,List.of(FractureGeometry.Crack.of(perpendicular,point,600)));
        check(!FractureGeometry.crackSegments(visible).isEmpty(),"surface crack not visible");
        int marks=0;
        for(int i=0;i<16;i++){
            var base=FractureGeometry.fresh(i);var face=FractureGeometry.mesh(base).faces().getFirst();
            var hit=FractureGeometry.strikeDirected(base,face.plane(),face.center(),.7,30,90,1);
            if(hit.result()!=FractureGeometry.Result.SHATTER&&!FractureGeometry.crackSegments(hit.shape()).isEmpty())marks++;
        }
        check(marks>0,"strong strikes leave no visible local marks");
        var invalid=false;try{FractureGeometry.preview(s,f.plane(),point,.6,42,360,1);}catch(IllegalArgumentException ex){invalid=true;}
        check(invalid,"invalid direction accepted");
        System.out.println("Primitive directed fracture verification PASS");
    }
    public static FractureGeometry.Shape toolFixture(FractureGeometry.ToolKind kind,int firstSeed){
        for(int seed=firstSeed;seed<firstSeed+64;seed++){
            var s=FractureGeometry.fresh(seed);var random=new Random(seed*31L+47);
            for(int i=0;i<20;i++){
                var m=FractureGeometry.mesh(s);if(m.faces().isEmpty())break;
                var f=m.faces().get(random.nextInt(m.faces().size()));
                var h=FractureGeometry.strikeDirected(s,f.plane(),f.center(),.24+random.nextDouble()*.36,30+random.nextInt(25),random.nextInt(360),1);
                if(h.result()==FractureGeometry.Result.SHATTER)break;s=h.shape();
                if(FractureGeometry.evaluate(s,kind).usable())return s;
            }
        }
        throw new IllegalStateException("no usable "+kind);
    }
    public static void toolChecks(){
        for(var kind:FractureGeometry.ToolKind.values()){
            check(!FractureGeometry.evaluate(FractureGeometry.fresh(3),kind).usable(),"unworked blank accepted "+kind);
            var a=toolFixture(kind,0);var b=toolFixture(kind,64);
            var q=FractureGeometry.evaluate(a,kind);var r=FractureGeometry.evaluate(b,kind);
            check(q.usable()&&r.usable()&&q.durability()>0&&r.durability()>0,"invalid "+kind);
            check(Math.abs(q.suitability()-r.suitability())>1e-6||q.durability()!=r.durability(),"identical properties "+kind);
            var damaged=new FractureGeometry.Shape(a.seed(),a.cuts(),Math.min(999,a.damage()+200),a.revision(),a.cracks());
            check(FractureGeometry.evaluate(damaged,kind).durability()<=q.durability(),"damage increased durability "+kind);
            System.out.println("Primitive tool profile PASS "+kind+" suitability="+q.suitability()+" durability="+q.durability());
        }
        var a=toolFixture(FractureGeometry.ToolKind.SWORD,0);
        check(Math.abs(FractureGeometry.evaluate(a,FractureGeometry.ToolKind.SWORD).suitability()-FractureGeometry.evaluate(a,FractureGeometry.ToolKind.HOE).suitability())>1e-6,"profiles identical");
    }
    public static void main(String[] args){run();}
}
