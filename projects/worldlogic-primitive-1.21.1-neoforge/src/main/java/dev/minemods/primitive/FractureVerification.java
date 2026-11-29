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
        System.out.println("Primitive geometry verification PASS chips="+chips+" usable="+usable+" broken="+broken+" durabilityVariants="+durability.size());
    }
    public static void main(String[] args){run();}
}
