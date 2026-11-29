package dev.minemods.traumacraft.health;

import dev.minemods.traumacraft.event.DeathReports;
import dev.minemods.traumacraft.integration.WorldLogicBridge;
import dev.minemods.traumacraft.medical.TreatmentManager;
import dev.minemods.traumacraft.network.ModNetwork;
import dev.minemods.worldlogic.api.WorldLogicApi;
import dev.minemods.worldlogic.api.PhysicalMaterials;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.chat.Component;
import java.util.Set;
import java.util.Comparator;

/** Trauma owns injury; Core owns the original block material and mining effort. */
public final class BareHandMining {
    private BareHandMining(){}
    private static final Set<String> ROCK=Set.of("stone","granite","diorite","andesite","deepslate","blackstone","basalt","sandstone","limestone","shale","slate","gneiss","volcanic_tuff","calcite","dripstone","end_stone","netherrack","obsidian","quartz","prismarine","bedrock");
    public enum Hazard { NONE(0), WOOD(.35f), STONE(1f);
        public final float damageFraction;
        Hazard(float fraction){damageFraction=fraction;}
        public float bleedingChance(){return this==NONE?0:.20f;}
    }
    public static Hazard hazard(BlockState state){
        if(state==null||state.isAir()||state.is(BlockTags.LEAVES))return Hazard.NONE;
        if(state.is(BlockTags.LOGS)||state.is(BlockTags.PLANKS))return Hazard.WOOD;
        if(state.is(BlockTags.BASE_STONE_OVERWORLD)||state.is(BlockTags.BASE_STONE_NETHER))return Hazard.STONE;
        var profile=WorldLogicApi.physicalBlock(state);
        if(profile!=null){
            var dominant=profile.components().stream().max(Comparator.comparingDouble(PhysicalMaterials.Component::volumeM3)).orElse(null);
            if(dominant!=null){
                var id=dominant.materialId();
                if(PhysicalMaterials.woodProperties(id).isPresent()&&dominant.volumeM3()>=.08)return Hazard.WOOD;
                if(ROCK.contains(id.getPath()))return Hazard.STONE;
            }
        }
        String family=WorldLogicApi.materialFamily(state);
        if("wood".equals(family))return Hazard.WOOD;
        if("ricochet_stone".equals(family))return Hazard.STONE;
        return Hazard.NONE;
    }
    public static Hazard risk(BlockState state,ItemStack held){
        return held!=null&&held.isEmpty()?hazard(state):Hazard.NONE;
    }
    static boolean bleeding(Hazard hazard,float roll){return hazard!=Hazard.NONE&&roll>=0&&roll<hazard.bleedingChance();}
    public static boolean apply(BodyState body,BodyPart arm,Hazard hazard,float roll){
        if(body==null||(arm!=BodyPart.LEFT_ARM&&arm!=BodyPart.RIGHT_ARM)||hazard==null||hazard==Hazard.NONE||body.health(arm)<=0)return false;
        boolean bleed=bleeding(hazard,roll);
        body.wound(arm,arm.maximum*hazard.damageFraction,bleed?WoundKind.LACERATION:WoundKind.CONTUSION);
        if(bleed)body.setBleeding(arm,1);
        return true;
    }
    public static void completed(ServerPlayer p,Hazard hazard){
        if(!WorldLogicBridge.active(p)||hazard==Hazard.NONE)return;
        var body=BodyStates.get(p);var arm=WorldLogicBridge.mainArm(p);
        var before=TraumaHistory.Snapshot.of(body);
        if(!apply(body,arm,hazard,p.getRandom().nextFloat()))return;
        TreatmentManager.cancel(p);
        DeathReports.observe(p,TraumaHistory.Kind.IMPACT,DeathReport.Origin.OTHER,before,body);
        BodyStates.flush(p);
        ModNetwork.sync(p);
        if(p.connection!=null&&!(p instanceof net.neoforged.neoforge.common.util.FakePlayer))
            p.displayClientMessage(Component.translatable(hazard==Hazard.WOOD?"mining.traumacraft.wood":"mining.traumacraft.stone"),true);
    }
}
