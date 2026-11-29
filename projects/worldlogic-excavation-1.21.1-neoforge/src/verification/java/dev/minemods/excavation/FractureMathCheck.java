package dev.minemods.excavation;
import java.util.*;
public final class FractureMathCheck {
    private static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    private static void run(int[] hits,boolean ore){
        var state=new FractureMath.State(0,0,0);int total=0;
        for(int i=0;i<9;i++){
            var plan=FractureMath.strike(state,hits[i%hits.length],i%6,ore);
            check(plan.work()>state.work(),"work");
            check(!ore||plan.units()>0,"each strike yields");
            check(plan.extracted()==total+plan.units(),"accounting");total+=plan.units();
            if(plan.complete()){check(total==(ore?9:0),"conservation");return;}
            check(NotchGeometry.get(plan.geometryKey()).remaining()<NotchGeometry.get(state.geometryKey()).remaining(),"geometry");
            state=new FractureMath.State(plan.work(),plan.extracted(),plan.key(),plan.geometryKey());
        }
        throw new AssertionError("bounded completion");
    }
    private static int column(int face,int u,int v,int d){
        return switch(face){case 0->(v*16+d)*16+u;case 1->(v*16+15-d)*16+u;case 2->(d*16+v)*16+u;case 3->((15-d)*16+v)*16+u;case 4->(u*16+v)*16+d;case 5->(u*16+v)*16+15-d;default->throw new IllegalArgumentException("face");};
    }
    private static void referenceProgressive(boolean[] solid,int stamp,int data){
        int face=stamp&7,u=(stamp>>>3)&15,v=(stamp>>>7)&15,depth=(stamp>>>11)&31;
        var fabric=NotchGeometry.Fabric.values()[data&7];int radius=(data>>>3)&7,work=(data>>>6)&255;
        int remaining=0;for(boolean voxel:solid)if(voxel)remaining++;
        int target=4096-(4096*work/FractureMath.COMPLETE);
        int remove=Math.min(remaining-1,Math.max(1,remaining-target));if(remove<=0)return;
        long[] ranks=new long[remaining];int n=0;
        for(int a=0;a<16;a++)for(int b=0;b<16;b++){
            int dx=Math.abs(a-u),dy=Math.abs(b-v);
            int lateral=switch(fabric){
                case ANGULAR->(dx+dy)*12+Math.max(dx,dy)*4;
                case SCALLOPED->(int)Math.round(Math.hypot(dx,dy)*18);
                case LAMINATED->face<2?dx*8+dy*24:dx*7+dy*34;
                case CRUMBLY->(dx+dy)*10+Math.max(dx,dy)*2;
                case GLASSY->(int)Math.round(Math.hypot(dx,dy)*14)+Math.abs(dx-dy)*4;
                default->(dx+dy)*12;
            };
            int lateralCost=lateral*4/radius,edge=Math.floorMod(a*31+b*17+stamp,7);
            for(int d=0;d<16;d++){
                int index=column(face,a,b,d);if(!solid[index])continue;
                int score=lateralCost+(d*36/Math.max(1,depth))+edge;
                ranks[n++]=((long)score<<12)|index;
            }
        }
        Arrays.sort(ranks,0,n);
        for(int i=0;i<remove;i++)solid[(int)(ranks[i]&4095)]=false;
    }
    private static void progressiveParity(){
        Random random=new Random(0x0EAC7A71);int cases=0;
        for(var fabric:NotchGeometry.Fabric.values())if(fabric!=NotchGeometry.Fabric.SOIL)
            for(int face=0;face<6;face++)for(int work:new int[]{36,72,108,144})for(int seed=0;seed<5;seed++){
                boolean[] expected=new boolean[4096];Arrays.fill(expected,true);
                for(int i=0;i<expected.length;i++)if(random.nextInt(20)==0)expected[i]=false;
                boolean[] actual=expected.clone();
                int u=(seed*3+face*2)&15,v=(seed*5+face)&15,depth=1+(seed*3)%16,radius=1+seed%5;
                int stamp=face|(u<<3)|(v<<7)|(depth<<11)|(7<<16)|(1<<19);
                int data=fabric.ordinal()|(radius<<3)|(work<<6);
                referenceProgressive(expected,stamp,data);
                NotchGeometry.progressive(actual,stamp,data);
                check(Arrays.equals(actual,expected),"Histogram selection changed exact old rank ordering");
                cases++;
            }
        System.out.println("EXCAVATION_GEOMETRY_SELECTION_PASS: "+cases+" exact stable-order parity cases");
    }
    public static void main(String[] args){
        check(FractureMath.hits(6,3,true)==5,"iron");
        check(FractureMath.hits(8,3,true)==3,"diamond");
        check(FractureMath.hits(6,1.5f,false)<5,"stone");
        for(int a=2;a<=9;a++)for(int b=2;b<=9;b++)for(int c=2;c<=9;c++){
            run(new int[]{a,b,c},true);run(new int[]{a,b,c},false);
        }
        for(int side=0;side<6;side++)for(int depth=1;depth<=15;depth++){
            var g=NotchGeometry.get(depth<<(side*4));
            int volume=g.boxes().stream().mapToInt(x->(x.x1()-x.x0())*(x.y1()-x.y0())*(x.z1()-x.z0())).sum();
            check(volume==g.remaining()&&volume>0&&volume<4096,"box volume");
            check(!g.faces().isEmpty(),"surface mesh");
        }
        // Every vanilla duration across representative tiers/categories; exact integer schedule and hard cap.
        int timingCases=0;
        for(int ticks=1;ticks<=600;ticks++)for(float speed:new float[]{1,2,4,6,8,9,12,25,100})for(int kind=0;kind<3;kind++){
            boolean ore=kind==1,soil=kind==2;
            var timing=FractureMath.timing(1f/ticks,speed,ore?3f:soil?.5f:1.5f,ore,soil);
            check(timing.targetTicks()==(long)timing.vanillaTicks()*(ore?4:3)/2,"category target");
            check(timing.targetTicks()<=2L*timing.vanillaTicks(),"hard cap");
            int elapsed=0;
            for(int n=1;n<timing.hits();n++){
                int gap=timing.gapAfter(n);check(gap>=(soil?1:4),"manual cadence");elapsed+=gap;
            }
            check(timing.hits()==1||elapsed==timing.targetTicks(),"exact schedule");
            if(timing.hits()==1){
                var plan=FractureMath.strike(new FractureMath.State(0,0,0),1,2,ore);
                check(plan.complete()&&plan.units()==(ore?9:0),"fast single strike");
            }
            timingCases++;
        }
        System.out.println("EXCAVATION_TIMING_PASS: "+timingCases+" duration/tier/category cases");
        for(int face=0;face<6;face++)for(int u=0;u<16;u+=3)for(int v=0;v<16;v+=3){
            var old=new FractureMath.State(0,0,0);
            var a=FractureMath.strike(old,9,face,u,v,true,123);
            var b=FractureMath.strike(new FractureMath.State(a.work(),a.extracted(),a.key(),a.geometryKey()),9,face^1,15-u,15-v,true,123);
            check(a.geometryKey().length()==15&&b.geometryKey().startsWith(a.geometryKey()),"append only");
            int stamp=Integer.parseInt(a.geometryKey().substring(6,11),16);
            check((stamp&7)==face&&((stamp>>>3)&15)==u&&((stamp>>>7)&15)==v,"first exact hit texel");
            check(NotchGeometry.get(b.geometryKey()).remaining()<NotchGeometry.get(a.geometryKey()).remaining(),"opposite face grows");
            check(NotchGeometry.get(a.geometryKey()).remaining()>0,"solid remains");
        }
        for(int face=0;face<6;face++){
            var old=new FractureMath.State(20,1,3<<(face*4));
            var a=FractureMath.strike(old,9,face,2,13,true,456);
            check(a.geometryKey().startsWith(NotchGeometry.legacy(old.key())),"old saves retain cuts");
            check(NotchGeometry.get(a.geometryKey()).remaining()<NotchGeometry.get(old.geometryKey()).remaining(),"legacy grows");
        }
        System.out.println("EXCAVATION_LOCAL_CUT_PASS: 216 positions, opposite faces and legacy migration");
        int contactCases=0;
        for(int i=1;i<=100;i++){
            double n=i/100d;
            var straight=StrikePhysics.contact(1,1,8,5);
            var weaker=StrikePhysics.contact(n,.55,4,7);
            check(straight.normalSpeedMps()>=weaker.normalSpeedMps()&&straight.penetrationScale()>weaker.penetrationScale(),"contact scale");
            check(weaker.penetrationScale()>=.35&&weaker.penetrationScale()<=1.35,"bounded penetration");
            contactCases++;
        }
        System.out.println("EXCAVATION_CONTACT_PASS: "+contactCases+" contact samples");
        progressiveParity();
        var normal=StrikePhysics.contact(1,1,7,5);
        var a=NotchGeometry.carve("000000",2,7,8,2,123,normal,NotchGeometry.Fabric.ANGULAR);
        var b=NotchGeometry.carve("000000",2,7,8,2,123,normal,NotchGeometry.Fabric.SCALLOPED);
        var c=NotchGeometry.carve("000000",2,7,8,2,123,normal,NotchGeometry.Fabric.LAMINATED);
        check(!NotchGeometry.get(a).boxes().equals(NotchGeometry.get(b).boxes())&&!NotchGeometry.get(b).boxes().equals(NotchGeometry.get(c).boxes()),"Different physical shapes");
        String layer=NotchGeometry.layer("000000",60);
        check(NotchGeometry.get(layer).remaining()==256*11,"Five top layers");
        check(NotchGeometry.get(NotchGeometry.layer(layer,120)).remaining()==256*6,"Ten top layers");
        System.out.println("EXCAVATION_FABRIC_LAYER_PASS");
        int volumeCases=0;
        for(int n=1;n<=600;n++){
            float p=1f/n;int expected=n;
            while(expected>1&&(expected-1)*p>=1f)expected--;
            while(expected*p<1f)expected++;
            check(FractureMath.timing(p,6,3,true,false).vanillaTicks()==expected,"Float vanilla boundary "+n);
        }
        for(var fabric:NotchGeometry.Fabric.values())if(fabric!=NotchGeometry.Fabric.SOIL)
            for(int seed=0;seed<40;seed++){
                var old=new FractureMath.State(0,0,0);
                for(int i=0;i<4;i++){
                    var next=FractureMath.strike(old,5,(seed+i)%6,7,8,true,seed,normal,fabric);
                    check(!next.complete()&&NotchGeometry.get(next.geometryKey()).remaining()==4096-4096*next.work()/180,"Exact progressive volume");
                    old=new FractureMath.State(next.work(),next.extracted(),next.key(),next.geometryKey());volumeCases++;
                }
            }
        for(var fabric:NotchGeometry.Fabric.values())if(fabric!=NotchGeometry.Fabric.SOIL){
            int changed=0;
            for(int seed=0;seed<40;seed++){
                var narrow=NotchGeometry.carveProgressive("000000",2,7,8,2,seed,new StrikePhysics.Contact(4,1,1,.9),fabric,36);
                var wide=NotchGeometry.carveProgressive("000000",2,7,8,2,seed,new StrikePhysics.Contact(4,1,1,1.25),fabric,36);
                if(!NotchGeometry.get(narrow).boxes().equals(NotchGeometry.get(wide).boxes()))changed++;
            }
            check(changed>0,"Persisted shoulder effect "+fabric);
        }
        System.out.println("EXCAVATION_PROGRESSIVE_PASS: "+volumeCases+" volume stages, 600 float boundary cases");
        // Compare warmed-prefix replay with full cold reconstruction, including legacy and soil stamps.
        for(int face=0;face<6;face++)for(int seed=0;seed<12;seed++){
            String key=NotchGeometry.legacy(1<<(face*4));
            NotchGeometry.get(key);
            for(int stage=1;stage<=4;stage++){
                String next=NotchGeometry.carveProgressive(key,(face+stage)%6,seed,15-seed,2,seed,normal,NotchGeometry.Fabric.ANGULAR,stage*36);
                var warm=NotchGeometry.get(next);
                NotchGeometry.clearCacheForVerification();
                var cold=NotchGeometry.get(next);
                check(warm.equals(cold),"Prefix cache must preserve exact collision and face mesh");
                key=next;
            }
        }
        String soil=NotchGeometry.layer("000000",60);
        NotchGeometry.get(soil);
        String soilNext=NotchGeometry.layer(soil,120);
        var warmSoil=NotchGeometry.get(soilNext);
        NotchGeometry.clearCacheForVerification();
        check(warmSoil.equals(NotchGeometry.get(soilNext)),"Soil prefix preserves geometry");
        for(int seed=0;seed<160;seed++)NotchGeometry.get(NotchGeometry.carveProgressive("000000",seed%6,seed%16,(seed/16)%16,2,seed,normal,NotchGeometry.Fabric.ANGULAR,36));
        check(NotchGeometry.cacheSize()<=128,"bounded cache after churn");
        System.out.println("EXCAVATION_PREFIX_PASS: 288 warm/cold rock stages, soil and bounded cache churn");
        System.out.println("EXCAVATION_MATH_PASS: 1024 mixed-tool sequences, 90 directional geometries, conserved reserve and bounded cache");
    }
}
