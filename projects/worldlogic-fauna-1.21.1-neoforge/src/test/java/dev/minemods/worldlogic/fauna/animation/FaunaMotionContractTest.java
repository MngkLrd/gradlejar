package dev.minemods.worldlogic.fauna.animation;

import java.util.*;
import dev.minemods.worldlogic.fauna.animation.FaunaRoutineClips.Routine;
import dev.minemods.worldlogic.fauna.api.*;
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
        var catalog=FaunaRoutineClips.all();
        require(catalog.size()==17,"all species have routines");
        var signatures=new HashSet<dev.minemods.worldlogic.api.WorldLogicAnimations.Clip>();
        int routineCount=0;
        for(var species:FaunaSpecies.all()){
            var speciesClips=FaunaRoutineClips.forSpecies(species.path());
            var expected=EnumSet.of(Routine.IDLE,Routine.REST);
            if(FaunaBehaviorPresets.find(species.id()).orElseThrow().groundForaging())expected.add(Routine.FORAGE);
            var behavior=FaunaInteractionPresets.find(species.id()).orElseThrow();
            if(behavior.defense()!=FaunaInteractionPresets.Defense.NONE)expected.add(Routine.GUARD);
            if(behavior.rivalry())expected.add(Routine.RIVAL);
            require(speciesClips.keySet().equals(expected),"actual routine eligibility "+species.id());
            var bones=new HashSet<>(Set.of("ground_root","skull","body","tail","left_ear","right_ear","left_front_leg","right_front_leg","left_hind_leg","right_hind_leg","left_front_shin","right_front_shin","left_hind_shin","right_hind_shin"));
            if(Set.of("red_deer","brown_bear","moose","european_bison","african_wild_dog","reindeer","saiga","musk_ox","wildebeest").contains(species.path()))bones.add("neck");
            if(Set.of("brown_bear","wild_boar","lynx","african_wild_dog","snow_leopard","badger","wolverine","spotted_hyena").contains(species.path()))bones.add("jaw");
            if(Set.of("red_squirrel","snow_leopard").contains(species.path()))bones.add("tail_mid");
            if(Set.of("red_squirrel","snow_leopard","lynx","wild_boar","european_bison","african_wild_dog","wolverine","wildebeest","spotted_hyena").contains(species.path()))bones.add("tail_tip");
            for(var entry:speciesClips.entrySet()){
                var clip=entry.getValue();routineCount++;
                require(signatures.add(clip),"distinct authored clip "+species.id()+"/"+entry.getKey());
                require(clip.loop()&&clip.fadeInTicks()>0&&clip.fadeOutTicks()>0,"smooth routine loop");
                require(clip.time(clip.lengthTicks())==0,"Core loop seam");
                if(entry.getKey()==Routine.REST){
                    require(clip.fadeInTicks()==16&&clip.fadeOutTicks()==12,"rest entry and exit envelope");
                    require(clip.tracks().stream().filter(t->t.bone().endsWith("_leg")||t.bone().endsWith("_shin")).count()==8,"all limbs folded");
                    require(clip.tracks().stream().anyMatch(t->t.bone().equals("ground_root")),"whole-model support");
                    for(var track:clip.tracks())if(track.bone().endsWith("_leg")||track.bone().endsWith("_shin")){
                        require(Math.abs(track.sample(0).rx())>=.25f,"non-standing limb");
                        require(track.sample(0).equals(track.sample(clip.lengthTicks()/2f)),"no standing within sleep loop");
                    }
                }
                require(clip.weight(0,100)==0&&clip.weight(20,0)==0,"Core fades");
                for(var track:clip.tracks()){
                    require(bones.contains(track.bone()),"actual species bone "+species.id()+"/"+track.bone());
                    require(track.sample(0).equals(track.sample(clip.lengthTicks())),"seamless track "+track.bone());
                    for(float tick=0;tick<=clip.lengthTicks();tick+=.25f){
                        var pose=track.sample(tick);samples++;
                        boolean resting=entry.getKey()==Routine.REST;
                        float xLimit=resting?3.1f:track.bone().equals("neck")&&entry.getKey()==Routine.FORAGE?1.7f:.85f;
                        require(Float.isFinite(pose.rx())&&Math.abs(pose.rx())<=xLimit&&Math.abs(pose.ry())<=(resting?1f:.4f)&&Math.abs(pose.rz())<=(resting?.6f:.4f)&&Math.abs(pose.sy())<=.04f&&Math.abs(pose.y())<=16,"bounded pose");
                    }
                    tracks++;
                }
            }
        }
        require(routineCount==67,"67 eligible routine clips");
        require(FaunaRoutineClips.forSpecies(null).isEmpty()&&FaunaRoutineClips.forSpecies("missing").isEmpty(),"unknown species has no routine");
        try{catalog.clear();throw new AssertionError("mutable routine catalog");}catch(UnsupportedOperationException expected){}
        System.out.println("FAUNA_MOTION_CONTRACT_PASSED routines="+routineCount+" tracks="+tracks+" samples="+samples);
    }
}
