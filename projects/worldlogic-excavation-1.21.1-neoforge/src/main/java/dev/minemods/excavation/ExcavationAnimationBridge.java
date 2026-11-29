package dev.minemods.excavation;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import dev.minemods.worldlogic.api.WorldLogicAnimations;
import dev.minemods.worldlogic.api.WorldLogicCapabilities;

/** Thin addon adapter. Core owns playback, transitions, action lifetime and client replication. */
final class ExcavationAnimationBridge {
    private static volatile WorldLogicAnimations.Contract contract;
    private ExcavationAnimationBridge(){}
    static void register(){
        if(contract!=null)return;
        var api=WorldLogicCapabilities.find(WorldLogicAnimations.KEY,0)
            .orElseThrow(()->new IllegalStateException("WorldLogic Core 1.5.8 animation API v1 rev0 is required"));
        for(Map.Entry<net.minecraft.resources.ResourceLocation,WorldLogicAnimations.Clip> entry:MiningAnimationClips.all().entrySet())
            api.registerClip(entry.getKey(),entry.getValue());
        for(var entry:MiningAnimationClips.all().entrySet())
            if(api.clip(entry.getKey()).filter(entry.getValue()::equals).isEmpty())
                throw new IllegalStateException("Core did not retain registered mining clip "+entry.getKey());
        contract=api;
    }
    static boolean play(ServerPlayer player,boolean soil){
        var api=contract;
        if(api==null)throw new IllegalStateException("Excavation animation clips were not registered");
        var id=MiningAnimationClips.id(soil,player.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT);
        var clip=api.clip(id).orElseThrow(()->new IllegalStateException("Missing mining animation clip "+id));
        return api.play(player,id,45,clip.lengthTicks()).isPresent();
    }
}
