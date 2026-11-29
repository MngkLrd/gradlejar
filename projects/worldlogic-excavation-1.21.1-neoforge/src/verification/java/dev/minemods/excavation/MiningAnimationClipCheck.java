package dev.minemods.excavation;
import java.util.HashMap;
import java.util.Map;
import dev.minemods.worldlogic.api.WorldLogicAnimations.Clip;
import dev.minemods.worldlogic.api.WorldLogicAnimations.Pose;
import dev.minemods.worldlogic.api.WorldLogicAnimations.Track;
public final class MiningAnimationClipCheck {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}
    public static void main(String[] args){
        Map<String,Clip> clips=new HashMap<>();
        MiningAnimationClips.all().forEach((id,clip)->clips.put(id.getPath(),clip));
        check(clips.size()==4,"Four clips required: pickaxe/shovel x right/left");
        for(var entry:MiningAnimationClips.all().entrySet()){
            Clip clip=entry.getValue();String path=entry.getKey().getPath();
            check(clip.lengthTicks()==8&&!clip.loop(),"Finite eight-tick action "+path);
            Map<String,Track> tracks=new HashMap<>();for(Track t:clip.tracks())tracks.put(t.bone(),t);
            check(tracks.containsKey("body")&&tracks.containsKey("main_hand")&&tracks.containsKey("off_hand")&&tracks.containsKey("mining_support"),"Body and first-person tracks "+path);
            String main=path.endsWith("_right")?"right_arm":"left_arm";
            String support=path.endsWith("_right")?"left_arm":"right_arm";
            check(tracks.containsKey(main)&&tracks.containsKey(support),"Both physical arm tracks "+path);
            for(Track track:clip.tracks()){
                check(track.frames().size()>=4,"Enough animation samples "+path+"/"+track.bone());
                check(track.frames().get(0).tick()==0&&track.frames().get(track.frames().size()-1).tick()==8,"Neutral clip endpoints "+path+"/"+track.bone());
                check(track.frames().get(0).pose().equals(Pose.ZERO)&&track.frames().get(track.frames().size()-1).pose().equals(Pose.ZERO),"Neutral pose endpoints "+path+"/"+track.bone());
            }
            check(tracks.get(main).frames().stream().anyMatch(k->k.tick()==2&&Math.abs(k.pose().rx())>.2f),"Visible impact arc "+path);
        }
        System.out.println("EXCAVATION_ANIMATION_CLIPS_PASS: four Core clips, two tools, both dominant hands, first-person and third-person tracks");
    }
}
