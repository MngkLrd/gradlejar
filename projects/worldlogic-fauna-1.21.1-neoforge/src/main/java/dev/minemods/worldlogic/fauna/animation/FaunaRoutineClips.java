package dev.minemods.worldlogic.fauna.animation;

import dev.minemods.worldlogic.api.WorldLogicAnimations.*;
import dev.minemods.worldlogic.fauna.api.*;
import java.util.*;

/** Original species-authored additive clips. Core owns playback, blending and network sync; Fauna maps authoritative Core behavior modes to these clips. */
public final class FaunaRoutineClips {
    private FaunaRoutineClips(){}
    public enum Routine { IDLE, FORAGE, REST, GUARD, RIVAL }
    private enum Style { BROWSER, GRAZER, ROOTER, RODENT, BEAR, FELINE, CANID, MUSTELID, HYENA }
    // Durations in ticks; rotations in radians. All optional joints match FaunaModel.
    private record Tuning(Style style,boolean neck,boolean jaw,boolean mid,boolean tip,
                          int idle,int rest,int forage,int alert,int rival,
                          float ear,float tail,float restPitch,float feedingPitch,float alertPitch,float contest){}
    private static Tuning t(Style style,boolean neck,boolean jaw,boolean mid,boolean tip,
                            int idle,int rest,int forage,int alert,int rival,
                            float ear,float tail,float restPitch,float feedingPitch,float alertPitch,float contest){
        return new Tuning(style,neck,jaw,mid,tip,idle,rest,forage,alert,rival,ear,tail,restPitch,feedingPitch,alertPitch,contest);
    }
    private static final Map<String,Tuning> TUNING=Map.ofEntries(
        Map.entry("red_deer",t(Style.BROWSER,true,false,false,false,54,76,44,32,28,.26f,.10f,.16f,1.58f,-.21f,.31f)),
        Map.entry("brown_bear",t(Style.BEAR,true,true,false,false,76,94,0,42,0,.09f,.04f,.25f,0,-.16f,0)),
        Map.entry("wild_boar",t(Style.ROOTER,false,true,false,true,43,64,28,30,24,.21f,.25f,.19f,.42f,-.10f,.28f)),
        Map.entry("lynx",t(Style.FELINE,false,true,false,true,48,82,0,27,0,.24f,.13f,.24f,0,-.08f,0)),
        Map.entry("red_squirrel",t(Style.RODENT,false,false,true,true,26,48,0,18,0,.23f,.32f,.11f,0,-.17f,0)),
        Map.entry("moose",t(Style.BROWSER,true,false,false,false,69,92,55,38,34,.18f,.06f,.19f,1.46f,-.18f,.24f)),
        Map.entry("european_bison",t(Style.GRAZER,true,false,false,true,71,96,46,36,32,.14f,.19f,.23f,.92f,-.13f,.26f)),
        Map.entry("african_wild_dog",t(Style.CANID,true,true,false,true,38,63,0,22,0,.27f,.30f,.19f,0,-.20f,0)),
        Map.entry("reindeer",t(Style.BROWSER,true,false,false,false,58,80,40,31,30,.20f,.08f,.18f,1.48f,-.19f,.29f)),
        Map.entry("saiga",t(Style.GRAZER,true,false,false,false,34,58,32,20,23,.19f,.11f,.13f,1.12f,-.23f,.22f)),
        Map.entry("snow_leopard",t(Style.FELINE,false,true,true,true,62,90,0,31,0,.16f,.34f,.27f,0,-.09f,0)),
        Map.entry("badger",t(Style.MUSTELID,false,true,false,false,42,68,0,26,0,.12f,.09f,.20f,0,-.07f,0)),
        Map.entry("wolverine",t(Style.MUSTELID,false,true,false,true,39,73,0,24,0,.16f,.21f,.22f,0,-.12f,0)),
        Map.entry("musk_ox",t(Style.GRAZER,true,false,false,false,82,108,58,43,38,.08f,.06f,.21f,.95f,-.10f,.23f)),
        Map.entry("lemming",t(Style.RODENT,false,false,false,false,22,44,20,17,0,.14f,.04f,.09f,.18f,-.12f,0)),
        Map.entry("wildebeest",t(Style.GRAZER,true,false,false,true,47,70,37,29,25,.22f,.26f,.17f,1.30f,-.16f,.32f)),
        Map.entry("spotted_hyena",t(Style.HYENA,false,true,false,true,46,75,0,25,0,.25f,.18f,.21f,0,-.06f,0))
    );
    // Additive model-space pose authored against each actual rig. Root support is solved by Core.
    private record RestPose(float front,float frontShin,float hind,float hindShin,float roll,
                            float neck,float head,float headYaw,float tailPitch,float tailYaw,
                            float tipPitch,float midYaw,float tipYaw,float bodyCenterY,float lower){}
    private static final Map<String,RestPose> REST_POSES=Map.ofEntries(
        Map.entry("red_deer",new RestPose(1.75f,-2.90f,-1.95f,-1.15f,0.04f,0.65f,0.10f,0.38f,0.00f,0.00f,0.00f,0.00f,0.00f,9.00f,8.90f)),
        Map.entry("brown_bear",new RestPose(1.95f,1.15f,-1.95f,-1.15f,0.35f,0.03f,0.10f,0.30f,0.15f,0.00f,0.00f,0.00f,0.00f,10.00f,3.86f)),
        Map.entry("wild_boar",new RestPose(1.95f,0.85f,-1.95f,-0.85f,0.04f,0.00f,-0.25f,0.16f,0.12f,0.00f,0.25f,0.00f,0.30f,12.00f,4.86f)),
        Map.entry("lynx",new RestPose(1.95f,-2.90f,-1.95f,-1.15f,0.48f,0.00f,0.10f,0.35f,0.15f,0.00f,0.30f,0.00f,0.35f,12.00f,6.50f)),
        Map.entry("red_squirrel",new RestPose(1.95f,-2.65f,-1.95f,-1.15f,0.12f,0.00f,-0.06f,0.22f,0.35f,0.65f,0.25f,0.65f,0.45f,19.00f,1.89f)),
        Map.entry("moose",new RestPose(1.95f,-2.90f,-1.95f,-1.15f,0.04f,0.45f,0.10f,0.30f,0.00f,0.00f,0.00f,0.00f,0.00f,6.00f,11.56f)),
        Map.entry("european_bison",new RestPose(1.55f,-2.75f,-1.55f,-0.55f,0.04f,-0.12f,-0.12f,0.12f,1.12f,0.00f,0.35f,0.00f,0.25f,8.00f,5.86f)),
        Map.entry("african_wild_dog",new RestPose(1.55f,-2.90f,-1.95f,-0.55f,0.28f,0.08f,0.08f,0.25f,0.40f,0.45f,0.25f,0.00f,0.40f,13.00f,5.41f)),
        Map.entry("reindeer",new RestPose(1.95f,-2.90f,-1.95f,2.90f,0.04f,0.55f,0.10f,0.30f,0.00f,0.00f,0.00f,0.00f,0.00f,9.00f,8.95f)),
        Map.entry("saiga",new RestPose(1.95f,1.15f,-1.95f,-1.15f,0.04f,0.12f,-0.06f,0.20f,0.00f,0.00f,0.00f,0.00f,0.00f,13.00f,6.94f)),
        Map.entry("snow_leopard",new RestPose(1.95f,1.15f,-1.95f,-1.15f,0.48f,0.00f,0.10f,0.38f,0.44f,0.84f,0.10f,0.85f,0.85f,12.00f,5.82f)),
        Map.entry("badger",new RestPose(1.55f,0.55f,-1.95f,-0.55f,0.16f,0.00f,-0.13f,0.20f,0.18f,0.00f,0.00f,0.00f,0.00f,17.00f,1.58f)),
        Map.entry("wolverine",new RestPose(1.55f,0.55f,-1.95f,-0.85f,0.26f,0.00f,0.05f,0.22f,0.25f,0.40f,0.15f,0.00f,0.45f,15.00f,3.48f)),
        Map.entry("musk_ox",new RestPose(1.55f,-2.75f,-1.55f,2.90f,0.03f,0.02f,-0.10f,0.15f,0.25f,0.00f,0.00f,0.00f,0.00f,10.00f,3.77f)),
        Map.entry("lemming",new RestPose(1.95f,1.15f,-1.95f,-1.15f,0.00f,0.00f,-0.10f,0.12f,0.00f,0.00f,0.00f,0.00f,0.00f,21.00f,0.37f)),
        Map.entry("wildebeest",new RestPose(1.75f,-2.90f,-1.95f,-1.15f,0.04f,0.19f,0.04f,0.22f,1.20f,0.00f,0.25f,0.00f,0.22f,9.00f,8.90f)),
        Map.entry("spotted_hyena",new RestPose(1.55f,-2.75f,-1.95f,-0.85f,0.26f,0.00f,0.06f,0.24f,0.40f,0.30f,0.25f,0.00f,0.30f,13.00f,6.07f))
    );
    private static Pose rot(float x,float y,float z){return new Pose(0,0,0,x,y,z,0,0,0);}
    private static Pose breath(float y){return new Pose(0,0,0,0,0,0,0,y,0);}
    /** Quarter phases permit asymmetrical anticipation/settle, with exact loop seams. */
    private static Track cycle(String bone,int n,Pose a,Pose b,Pose c,Pose d){
        return new Track(bone,List.of(new Keyframe(0,a,Curve.SMOOTH),
            new Keyframe(n*.25f,b,Curve.SMOOTH),new Keyframe(n*.5f,c,Curve.SMOOTH),
            new Keyframe(n*.75f,d,Curve.SMOOTH),new Keyframe(n,a,Curve.SMOOTH)));
    }
    private static Track wave(String bone,int n,Pose a,Pose b){return cycle(bone,n,a,b,b,a);}
    private static Clip loop(int n,int fade,List<Track> tracks){return new Clip(n,true,fade,fade,tracks);}
    private static void ears(List<Track> out,int n,float x,float a){
        out.add(cycle("left_ear",n,rot(x,0,0),rot(x,-a*.45f,a),rot(x,0,0),rot(x,a*.16f,-a*.18f)));
        out.add(cycle("right_ear",n,rot(x,0,0),rot(x,0,0),rot(x,a*.45f,-a),rot(x,-a*.12f,a*.18f)));
    }
    private static void tail(List<Track> out,int n,Tuning t,float a,float pitch){
        out.add(cycle("tail",n,rot(pitch,0,0),rot(pitch,a,0),rot(pitch,0,0),rot(pitch,-a,0)));
        if(t.mid())out.add(cycle("tail_mid",n,rot(0,-a*.35f,0),rot(0,0,0),rot(0,a*.6f,0),rot(0,0,0)));
        if(t.tip())out.add(cycle("tail_tip",n,rot(0,-a*.22f,0),rot(0,-a*.3f,0),rot(0,a*.22f,0),rot(0,a*.3f,0)));
    }
    private static Clip idle(Tuning t){
        int n=t.idle();var out=new ArrayList<Track>();
        float turn=switch(t.style()){case RODENT->.19f;case FELINE,CANID,HYENA->.12f;case BROWSER->.09f;default->.055f;};
        switch(t.style()){
            case ROOTER -> out.add(cycle("skull",n,rot(.08f,0,0),rot(.16f,turn,0),rot(.07f,0,0),rot(.14f,-turn,0)));
            case BEAR -> out.add(cycle("skull",n,Pose.ZERO,rot(-.12f,turn,0),rot(-.09f,0,0),rot(.035f,-turn,0)));
            case RODENT -> out.add(cycle("skull",n,Pose.ZERO,rot(-.07f,turn,.025f),rot(.03f,-turn*.4f,0),rot(-.055f,-turn,-.025f)));
            case FELINE -> out.add(cycle("skull",n,Pose.ZERO,rot(-.035f,turn,.02f),rot(-.035f,turn,.02f),rot(.015f,-turn*.6f,-.02f)));
            case CANID,HYENA -> out.add(cycle("skull",n,Pose.ZERO,rot(-.06f,turn,.075f),rot(-.04f,turn*.7f,.045f),rot(.02f,-turn,-.03f)));
            default -> out.add(cycle("skull",n,Pose.ZERO,rot(-.035f,turn,.02f),rot(.025f,0,0),rot(-.015f,-turn,-.02f)));
        }
        ears(out,n,0,t.ear());tail(out,n,t,t.tail()*.65f,t.style()==Style.RODENT&&t.mid()?-.10f:0);
        return loop(n,5,out);
    }
    private static Track hold(String bone,int n,Pose pose){return new Track(bone,List.of(new Keyframe(0,pose,Curve.SMOOTH),new Keyframe(n,pose,Curve.SMOOTH)));}
    private static Clip rest(String species,Tuning t){
        int n=t.rest();var out=new ArrayList<Track>();var p=Objects.requireNonNull(REST_POSES.get(species),species);
        // Entire model moves together (body, chest, rump, head, legs). Root recentering
        // compensates side lean; the authored offset is calibrated against each species' baked cuboid geometry.
        float center=(float)(p.bodyCenterY()*Math.sin(p.roll()));
        out.add(hold("ground_root",n,new Pose(center,p.lower(),0,0,0,p.roll(),0,0,0)));
        out.add(hold("left_front_leg",n,rot(p.front(),0,.03f)));
        out.add(hold("right_front_leg",n,rot(p.front(),0,-.03f)));
        out.add(hold("left_hind_leg",n,rot(p.hind(),0,.03f)));
        out.add(hold("right_hind_leg",n,rot(p.hind(),0,-.03f)));
        out.add(hold("left_front_shin",n,rot(p.frontShin(),0,0)));
        out.add(hold("right_front_shin",n,rot(p.frontShin(),0,0)));
        out.add(hold("left_hind_shin",n,rot(p.hindShin(),0,0)));
        out.add(hold("right_hind_shin",n,rot(p.hindShin(),0,0)));
        if(t.neck())out.add(wave("neck",n,rot(p.neck(),0,0),rot(p.neck()+.018f,0,0)));
        out.add(wave("skull",n,rot(p.head(),p.headYaw(),p.roll()*.25f),rot(p.head()+.022f,p.headYaw(),p.roll()*.25f)));
        out.add(wave("body",n,breath(.006f),breath(t.style()==Style.BEAR?.014f:.012f)));
        ears(out,n,.06f,t.ear()*.10f);
        // The large cat/squirrel tail curls across the flank; short tails remain still.
        out.add(wave("tail",n,rot(p.tailPitch(),p.tailYaw(),0),rot(p.tailPitch()+.012f,p.tailYaw()+t.tail()*.035f,0)));
        if(t.mid())out.add(hold("tail_mid",n,rot(0,p.midYaw(),0)));
        if(t.tip())out.add(hold("tail_tip",n,rot(p.tipPitch(),p.tipYaw(),0)));
        // Fade in once on REST entry; the looping pose holds rather than standing each cycle.
        // Fauna stops the clip on the authoritative mode change; Core blends it out.
        return new Clip(n,true,16,12,out);
    }
    private static Clip forage(Tuning t){
        int n=t.forage();var out=new ArrayList<Track>();float p=t.feedingPitch();
        switch(t.style()){
            case BROWSER,GRAZER -> {
                // Long, upright necks rotate farther than a horizontal bovid neck.
                // Compensate at the skull so the muzzle remains forward/down, not reversed.
                float compensation=Math.max(0,p-1.15f);
                out.add(cycle("neck",n,rot(p*.80f,0,0),rot(p,.06f,0),rot(p*.92f,-.035f,0),rot(p*.83f,0,0)));
                out.add(cycle("skull",n,rot(.08f-compensation*.75f,0,0),rot(.13f-compensation,0,0),rot(.10f-compensation*.85f,.03f,0),rot(.17f-compensation*.8f,0,0)));
            }
            case ROOTER -> {
                out.add(cycle("skull",n,rot(p*.6f,-.17f,0),rot(p,.18f,.04f),rot(p*.85f,-.18f,-.04f),rot(p*.7f,0,0)));
                out.add(cycle("jaw",n,Pose.ZERO,rot(.12f,0,0),Pose.ZERO,rot(.08f,0,0)));
            }
            case RODENT -> out.add(cycle("skull",n,rot(p,0,0),rot(p*.65f,.06f,0),rot(p,0,0),rot(p*.65f,-.06f,0)));
            default -> throw new IllegalStateException("Unsupported ground forage style "+t.style());
        }
        ears(out,n,0,t.ear()*.42f);tail(out,n,t,t.tail()*.32f,0);
        return loop(n,5,out);
    }
    private static Clip guard(Tuning t){
        int n=t.alert();var out=new ArrayList<Track>();float p=t.alertPitch();
        if(t.neck())out.add(wave("neck",n,rot(p*.45f,0,0),rot(p*.6f,0,0)));
        float turn=t.style()==Style.RODENT?.22f:t.style()==Style.CANID?.16f:.10f;
        out.add(cycle("skull",n,rot(p,0,0),rot(p,-turn,0),rot(p*.85f,0,0),rot(p,turn,0)));
        ears(out,n,t.style()==Style.FELINE?-.12f:-.06f,t.ear()*.52f);
        if(t.jaw())out.add(wave("jaw",n,Pose.ZERO,rot(t.style()==Style.HYENA?.13f:.06f,0,0)));
        tail(out,n,t,t.tail()*.35f,t.style()==Style.CANID?-.18f:0);
        return loop(n,4,out);
    }
    private static Clip rival(Tuning t){
        int n=t.rival();var out=new ArrayList<Track>();float p=t.contest();
        if(t.neck())out.add(cycle("neck",n,rot(p*.45f,0,0),rot(p,0,0),rot(p*.65f,0,0),rot(p*.48f,0,0)));
        out.add(cycle("skull",n,rot(p*.42f,-.09f,0),rot(p*.7f,.06f,.045f),rot(p*.4f,.09f,0),rot(p*.55f,-.06f,-.045f)));
        if(t.style()==Style.ROOTER)out.add(wave("jaw",n,Pose.ZERO,rot(.1f,0,0)));
        ears(out,n,.035f,t.ear()*.55f);tail(out,n,t,t.tail()*.55f,0);
        return loop(n,4,out);
    }
    private static Map<String,Map<Routine,Clip>> build(){
        var all=new LinkedHashMap<String,Map<Routine,Clip>>();
        for(var p:FaunaSpecies.all()){
            var t=Objects.requireNonNull(TUNING.get(p.path()),p.path());
            var clips=new EnumMap<Routine,Clip>(Routine.class);
            clips.put(Routine.IDLE,idle(t));clips.put(Routine.REST,rest(p.path(),t));
            if(FaunaBehaviorPresets.find(p.id()).orElseThrow().groundForaging())clips.put(Routine.FORAGE,forage(t));
            var interaction=FaunaInteractionPresets.find(p.id()).orElseThrow();
            if(interaction.defense()!=FaunaInteractionPresets.Defense.NONE)clips.put(Routine.GUARD,guard(t));
            if(interaction.rivalry())clips.put(Routine.RIVAL,rival(t));
            all.put(p.path(),Map.copyOf(clips));
        }
        if(!all.keySet().equals(TUNING.keySet())||!all.keySet().equals(REST_POSES.keySet()))throw new IllegalStateException("Routine tuning catalog mismatch");
        return Map.copyOf(all);
    }
    private static final Map<String,Map<Routine,Clip>> CLIPS=build();
    public static Map<String,Map<Routine,Clip>> all(){return CLIPS;}
    public static Map<Routine,Clip> forSpecies(String species){return species==null?Map.of():CLIPS.getOrDefault(species,Map.of());}
    public static String path(String species,Routine routine){return "animal/"+species+"/"+routine.name().toLowerCase(Locale.ROOT);}
}
