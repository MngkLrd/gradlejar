package dev.minemods.worldlogic.fauna.animation;

import dev.minemods.worldlogic.api.WorldLogicAnimations.*;
import static dev.minemods.worldlogic.api.WorldLogicAnimations.Pose.ZERO;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Original species action tracks. Core owns playback, interpolation and replication. */
public final class FaunaMotionClips {
    private FaunaMotionClips(){}
    private static Pose rot(float x,float y,float z){return new Pose(0,0,0,x,y,z,0,0,0);}
    private static Keyframe k(float tick,Pose pose){return new Keyframe(tick,pose,Curve.SMOOTH);}
    private static Track track(String bone,int length,float peak,Pose pose){
        return new Track(bone,List.of(k(0,ZERO),k(peak,pose),k(length,ZERO)));
    }
    private static final Map<String,Clip> ATTACKS=Map.of(
        "brown_bear",new Clip(12,false,0,3,List.of(
            track("skull",12,3,rot(.23f,-.08f,0)),
            track("jaw",12,3,rot(.38f,0,0)),
            track("left_front_leg",12,3,rot(-.35f,0,.12f)),
            track("left_front_shin",12,3,rot(.35f,0,0)),
            track("left_ear",12,4,rot(0,0,.14f)),
            track("right_ear",12,4,rot(0,0,-.14f)))),
        "wild_boar",new Clip(10,false,0,3,List.of(
            track("skull",10,2,rot(-.32f,0,0)),
            track("jaw",10,3,rot(.12f,0,0)),
            track("left_ear",10,3,rot(0,0,.13f)),
            track("right_ear",10,3,rot(0,0,-.13f)))),
        "lynx",new Clip(10,false,0,3,List.of(
            track("skull",10,2,rot(.22f,0,.05f)),
            track("jaw",10,2,rot(.34f,0,0)),
            track("right_front_leg",10,2,rot(-.45f,0,-.10f)),
            track("right_front_shin",10,2,rot(.38f,0,0)),
            track("left_ear",10,3,rot(0,0,.19f)),
            track("right_ear",10,3,rot(0,0,-.19f))))
    );
    public static Map<String,Clip> attacks(){return ATTACKS;}
    public static Optional<Clip> attack(String species){return Optional.ofNullable(species==null?null:ATTACKS.get(species));}
    public static String path(String species){return "animal/"+species+"/attack";}
}
