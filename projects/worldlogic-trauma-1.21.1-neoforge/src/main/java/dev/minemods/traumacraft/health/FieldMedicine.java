package dev.minemods.traumacraft.health;

import dev.minemods.traumacraft.content.HerbSpecies;
import dev.minemods.traumacraft.disease.WaterIllness;
import dev.minemods.traumacraft.integration.SurfaceWater;
import dev.minemods.traumacraft.integration.WorldLogicBridge;
import dev.minemods.traumacraft.network.ModNetwork;
import dev.minemods.traumacraft.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;

/** Game-only field preparations; no real-world medical recipes or dosages. */
public final class FieldMedicine {
    private FieldMedicine(){}
    public static boolean special(ItemStack s){
        return s.is(ModItems.ANTISEPTIC.get())||dev.minemods.traumacraft.content.FieldPreparation.extract(s)||dev.minemods.traumacraft.content.FieldPreparation.stateful(s)||
            (s.is(ModItems.HERBAL_POULTICE.get())&&HerbSpecies.read(s)!=HerbSpecies.LEGACY);
    }
    public static boolean canApply(Player p,BodyState b,ItemStack s,BodyPart part){
        if(b==null||part==null)return false;
        if(s.is(ModItems.SPHAGNUM_DRESSING.get()))return dev.minemods.traumacraft.content.FieldPreparation.ready(s)&&b.bleeding(part)>0;
        if(b.health(part)<=0)return false;
        if(s.is(ModItems.BURN_SALVE.get()))return dev.minemods.traumacraft.content.FieldPreparation.ready(s)&&b.health(part)<part.maximum&&b.bleeding(part)==0&&!b.infected(part)&&(b.wounds(part)&WoundKind.BURN.bit)!=0;
        if(s.is(ModItems.ANTISEPTIC.get()))return b.canDisinfect(part);
        var species=HerbSpecies.read(s);
        if(dev.minemods.traumacraft.content.FieldPreparation.extract(s)){
            if(HerbSpecies.dry(s)!=HerbSpecies.DRY_SECONDS)return false;
            return switch(species){
                case WATER_MINT,MARSHMALLOW -> p!=null&&part==BodyPart.STOMACH&&WaterIllness.canTreat(p);
                case WILLOW_BARK -> part==BodyPart.CHEST&&b.pain()>0&&b.painkillerTicks()==0;
                default -> false;
            };
        }
        if(!s.is(ModItems.HERBAL_POULTICE.get()))return false;
        return switch(species){
            case CHAMOMILE -> MedicalAction.canApply(b,dev.minemods.traumacraft.item.MedicalItem.Type.HERBAL_POULTICE,part);
            case YARROW -> b.bleeding(part)>0;
            case PLANTAIN -> b.canRinse(part);
            case CALENDULA -> b.canDisinfect(part)&&!b.infected(part)&&HerbSpecies.dry(s)==HerbSpecies.DRY_SECONDS;
            default -> false;
        };
    }
    public static boolean apply(Player p,BodyState b,ItemStack s,BodyPart part){
        if(!canApply(p,b,s,part))return false;
        if(s.is(ModItems.SPHAGNUM_DRESSING.get())){b.reduceBleeding(part);return true;}
        if(s.is(ModItems.BURN_SALVE.get())){b.heal(part,8*dev.minemods.traumacraft.integration.MetabolismBridge.read(p).treatment());b.setPainkillerTicks(Math.max(b.painkillerTicks(),600));return true;}
        if(s.is(ModItems.ANTISEPTIC.get()))return b.disinfect(part);
        return switch(HerbSpecies.read(s)){
            case CHAMOMILE -> MedicalAction.apply(p,b,dev.minemods.traumacraft.item.MedicalItem.Type.HERBAL_POULTICE,part);
            case YARROW -> {b.reduceBleeding(part);yield true;}
            case PLANTAIN -> b.rinse(part);
            case CALENDULA -> b.disinfect(part);
            case WATER_MINT -> WaterIllness.treat(p,90);
            case MARSHMALLOW -> WaterIllness.treat(p,120);
            case WILLOW_BARK -> {b.setPainkillerTicks(1200);yield true;}
            default -> false;
        };
    }
    public static boolean rinse(ServerPlayer p){
        if(!WorldLogicBridge.active(p)||!WorldLogicBridge.canTreat(p)||!p.isAlive()||p.isCreative()||p.isSpectator())return false;
        if(!p.getMainHandItem().is(ModItems.RAG_DRESSING.get())||p.isSprinting()||dev.minemods.traumacraft.climb.ClimbManager.active(p)||dev.minemods.traumacraft.medical.TreatmentManager.active(p))return false;
        if(WorldLogicBridge.functionsEnabled(p)&&(!PhysicalFunction.canUse(BodyStates.get(p),WorldLogicBridge.armForHand(p,InteractionHand.MAIN_HAND),false)||!PhysicalFunction.canUse(BodyStates.get(p),WorldLogicBridge.armForHand(p,InteractionHand.OFF_HAND),false)))return false;
        var b=BodyStates.get(p);BodyPart chosen=null;
        for(var part:BodyPart.values())if(b.canRinse(part)&&(chosen==null||b.contamination(part)>b.contamination(chosen)))chosen=part;
        if(chosen==null)return false;
        var water=p.getOffhandItem();
        if(SurfaceWater.transactional()){
            var q=SurfaceWater.preview(p,InteractionHand.OFF_HAND);
            if(q.isEmpty()||!SurfaceWater.withdraw(p,q.get()))return false;
        }else{
            if(!SurfaceWater.clean(water))return false;
            water.shrink(1);var empty=new ItemStack(Items.GLASS_BOTTLE);
            if(water.isEmpty())p.setItemInHand(InteractionHand.OFF_HAND,empty);
            else if(!p.getInventory().add(empty))p.drop(empty,false);
        }
        b.rinse(chosen);ModNetwork.sync(p);
        if(p.connection!=null)p.displayClientMessage(Component.translatable("wound.traumacraft.rinsed"),true);
        return true;
    }
    private static void check(boolean ok,String label){if(!ok)throw new IllegalStateException("Field medicine QA: "+label);}
    public static void verify(ServerPlayer p){
        var b=new BodyState();var arm=BodyPart.LEFT_ARM;
        b.wound(arm,5,WoundKind.CUT);check(b.contamination(arm)==25&&b.canRinse(arm),"fresh contamination");
        var y=new ItemStack(ModItems.HERBAL_POULTICE.get());HerbSpecies.write(y,HerbSpecies.YARROW,0);
        b.setBleeding(arm,2);check(apply(p,b,y,arm)&&b.bleeding(arm)==1,"yarrow lowers bleeding one stage");
        b.stopBleeding(arm);check(b.rinse(arm)&&b.contamination(arm)==0&&!b.rinse(arm),"rinse once");
        b.wound(arm,4,WoundKind.PUNCTURE);
        for(int i=0;i<60;i++)b.physiologySecond(true,false,1);
        check(b.infected(arm)&&!b.canRinse(arm),"untreated infection");
        var saved=b.serializeNBT(p.registryAccess());var reload=new BodyState();reload.deserializeNBT(p.registryAccess(),saved);
        check(reload.contamination(arm)==b.contamination(arm),"infection persisted");
        var antiseptic=new ItemStack(ModItems.ANTISEPTIC.get());
        check(apply(p,b,antiseptic,arm)&&!canApply(p,b,antiseptic,arm),"no repeated disinfect during treatment");
        for(int i=0;i<120;i++)b.physiologySecond(true,true,1);
        check(b.contamination(arm)==0&&!b.infected(arm),"gradual treatment");
        var willow=new ItemStack(ModItems.HERBAL_EXTRACT.get());HerbSpecies.write(willow,HerbSpecies.WILLOW_BARK,180);
        check(apply(p,b,willow,BodyPart.CHEST)&&b.painkillerTicks()==1200,"willow relief");
        b.reset();check(!canApply(p,b,antiseptic,arm)&&!canApply(p,b,willow,BodyPart.CHEST),"healthy rejected");
        if(!SurfaceWater.transactional()&&!net.neoforged.fml.ModList.get().isLoaded("hydration")){
            var actual=BodyStates.get(p);actual.reset();
            var main=p.getMainHandItem();var off=p.getOffhandItem();
            try{
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.RAG_DRESSING.get(),2));
                p.setItemInHand(InteractionHand.OFF_HAND,net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION,net.minecraft.world.item.alchemy.Potions.WATER));
                check(!rinse(p)&&p.getOffhandItem().is(Items.POTION),"healthy rinse does not consume");
                actual.wound(arm,5,WoundKind.CUT);actual.setBleeding(arm,2);
                check(!rinse(p)&&p.getOffhandItem().is(Items.POTION),"severe bleed rejects water");
                actual.stopBleeding(arm);
                check(rinse(p)&&p.getOffhandItem().is(Items.GLASS_BOTTLE)&&p.getMainHandItem().getCount()==2&&actual.contamination(arm)==0,"actual rinse consumes one water bottle, keeps dressing");
                check(!rinse(p),"empty bottle and clean wound rejected");
            }finally{p.setItemInHand(InteractionHand.MAIN_HAND,main);p.setItemInHand(InteractionHand.OFF_HAND,off);actual.reset();}
        }
        var illness=new dev.minemods.traumacraft.disease.DiseaseModel.State(dev.minemods.traumacraft.disease.DiseaseModel.Kind.GASTROENTERITIS,1,.5,0,1,0,0);
        try{
            for(var species:new HerbSpecies[]{HerbSpecies.WATER_MINT,HerbSpecies.MARSHMALLOW}){
                WaterIllness.store(p,illness);
                var oral=new ItemStack(ModItems.HERBAL_EXTRACT.get());HerbSpecies.write(oral,species,180);
                check(apply(p,b,oral,BodyPart.STOMACH)&&WaterIllness.load(p).support()==(species==HerbSpecies.WATER_MINT?90:120),"species-specific gut support");
                check(!canApply(p,b,oral,BodyPart.STOMACH),"support cannot stack");
            }
        }finally{WaterIllness.clear(p);}
    }
}
