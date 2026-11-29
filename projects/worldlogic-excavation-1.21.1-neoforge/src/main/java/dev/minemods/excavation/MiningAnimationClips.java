package dev.minemods.excavation;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import dev.minemods.worldlogic.api.WorldLogicAnimations.Clip;
import dev.minemods.worldlogic.api.WorldLogicAnimations.Curve;
import dev.minemods.worldlogic.api.WorldLogicAnimations.Keyframe;
import dev.minemods.worldlogic.api.WorldLogicAnimations.Pose;
import dev.minemods.worldlogic.api.WorldLogicAnimations.Track;

/** Immutable action clips consumed by Core's animation runtime. Times are server ticks; rotations are radians. */
final class MiningAnimationClips {
    private static final int LENGTH=8;
    private static final Map<ResourceLocation,Clip> CLIPS=build();
    private MiningAnimationClips(){}
    static Map<ResourceLocation,Clip> all(){return CLIPS;}
    static ResourceLocation id(boolean soil,boolean right){
        return ResourceLocation.fromNamespaceAndPath(Excavation.ID,"player/"+(soil?"shovel":"pickaxe")+(right?"_right":"_left"));
    }
    private static Map<ResourceLocation,Clip> build(){
        Map<ResourceLocation,Clip> clips=new LinkedHashMap<>();
        for(boolean soil:new boolean[]{false,true})for(boolean right:new boolean[]{true,false})
            clips.put(id(soil,right),create(soil,right));
        return Map.copyOf(clips);
    }
    private static Clip create(boolean soil,boolean right){
        float sign=right?1f:-1f;
        String main=right?"right_arm":"left_arm",support=right?"left_arm":"right_arm";
        float back=soil?-.78f:-1.02f,impact=soil?.46f:.62f,roll=soil?.28f:.22f;
        Track mainArm=track(main,
            k(0,Pose.ZERO),k(1,rot(back,.04f,sign*roll)),
            k(2,rot(impact,-.03f,-sign*.13f)),k(3,rot(impact*.42f,0,-sign*.06f)),
            k(5,rot(-.10f,0,0)),k(8,Pose.ZERO));
        Track supportArm=track(support,
            k(0,Pose.ZERO),k(1,rot(soil?-.34f:-.42f,0,-sign*.12f)),
            k(2,rot(soil?.12f:.18f,0,sign*.07f)),k(4,rot(.05f,0,0)),k(8,Pose.ZERO));
        Track body=track("body",
            k(0,Pose.ZERO),k(1,rot(0,0,sign*(soil?.10f:.07f))),
            k(2,rot(0,0,-sign*(soil?.05f:.03f))),k(5,Pose.ZERO),k(8,Pose.ZERO));
        Track mainHand=track("main_hand",
            k(0,Pose.ZERO),
            k(1,hand(0,soil?-.8f:-1.2f,soil?.4f:.6f,soil?-.44f:-.62f,.05f,soil?.18f:.12f)),
            k(2,hand(0,soil?.2f:.35f,soil?-.1f:-.2f,soil?.28f:.34f,-.02f,soil?-.08f:-.06f)),
            k(3,hand(0,.08f,0,.10f,0,-.02f)),k(5,Pose.ZERO),k(8,Pose.ZERO));
        Track offHand=track("off_hand",
            k(0,Pose.ZERO),k(1,hand(-1.0f,-.35f,.2f,-.20f,0,-.10f)),
            k(2,hand(-.4f,.18f,.1f,.10f,0,.04f)),k(5,Pose.ZERO),k(8,Pose.ZERO));
        Track supportMarker=track("mining_support",k(0,Pose.ZERO),k(1,Pose.ZERO),k(2,Pose.ZERO),k(5,Pose.ZERO),k(8,Pose.ZERO));
        return new Clip(LENGTH,false,1,2,List.of(mainArm,supportArm,body,mainHand,offHand,supportMarker));
    }
    private static Track track(String bone,Keyframe... frames){return new Track(bone,List.of(frames));}
    private static Keyframe k(float tick,Pose pose){return new Keyframe(tick,pose,Curve.SMOOTH);}
    private static Pose rot(float x,float y,float z){return new Pose(0,0,0,x,y,z,0,0,0);}
    private static Pose hand(float x,float y,float z,float rx,float ry,float rz){return new Pose(x,y,z,rx,ry,rz,0,0,0);}
}
