package dev.minemods.worldlogic.fauna.animation;

import java.util.Set;
import dev.minemods.worldlogic.api.WorldLogicAnimations.Pose;

public final class FaunaMotionContractTest {
    private static void require(boolean value,String what){if(!value)throw new AssertionError(what);}
    public static void main(String[] args){
        var clips=FaunaMotionClips.attacks();
        require(clips.keySet().equals(Set.of("brown_bear","wild_boar","lynx","moose","european_bison","african_wild_dog","snow_leopard","badger","wolverine","musk_ox","wildebeest","spotted_hyena")),"only native melee species");
        Set<String> rig=Set.of("tail_mid","neck","skull","jaw","left_ear","right_ear","left_front_leg","right_front_leg","left_front_shin","right_front_shin");
        int tracks=0,samples=0;
        for(var entry:clips.entrySet()){
            var clip=entry.getValue();
            require(!clip.loop()&&clip.fadeInTicks()==0&&clip.fadeOutTicks()==3,"bounded nonlooping attack");
            require(clip.time(-1)==0&&clip.time(1000)==clip.lengthTicks(),"Core clip clamp");
            require(clip.weight(0,clip.lengthTicks())==1&&clip.weight(clip.lengthTicks(),0)==0,"Core clip fade");
            require(FaunaMotionClips.attack(entry.getKey()).orElseThrow()==clip,"lookup");
            for(var track:clip.tracks()){
                tracks++;
                require(rig.contains(track.bone()),"semantic bone");
                require(track.sample(0).equals(Pose.ZERO)&&track.sample(clip.lengthTicks()).equals(Pose.ZERO),"returns to neutral");
                require(!track.sample(track.frames().get(1).tick()).equals(Pose.ZERO),"nonzero keyframe");
                for(float tick=0;tick<=clip.lengthTicks();tick+=.25f){
                    var pose=track.sample(tick);samples++;
                    require(Float.isFinite(pose.rx())&&Math.abs(pose.rx())<=.5f&&Math.abs(pose.ry())<=.5f&&Math.abs(pose.rz())<=.5f,"bounded motion");
                }
            }
        }
        require(FaunaMotionClips.attack("red_deer").isEmpty()&&FaunaMotionClips.attack("red_squirrel").isEmpty()&&FaunaMotionClips.attack(null).isEmpty(),"no unaccepted species action");
        try{clips.clear();throw new AssertionError("mutable clip catalog");}catch(UnsupportedOperationException expected){}
        System.out.println("FAUNA_MOTION_CONTRACT_PASSED tracks="+tracks+" samples="+samples);
    }
}
