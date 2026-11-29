package dev.minemods.traumacraft.content;
import dev.minemods.traumacraft.climb.ClimbManager;
import dev.minemods.traumacraft.health.*;
import dev.minemods.traumacraft.integration.SurfaceWater;
import dev.minemods.traumacraft.integration.WorldLogicBridge;
import dev.minemods.traumacraft.medical.TreatmentManager;
import dev.minemods.traumacraft.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import java.util.*;

/** Server-authoritative game preparation. No real-world medical formulation. */
public final class FieldPreparation {
    private FieldPreparation(){}
    private static final String READY="trauma_field_prepared";
    public static final int TICKS=80;
    private record Job(ServerLevel level,BlockPos pos,ItemStack held,ItemStack dose,ItemStack water,int start){}
    private static final Map<ServerPlayer,Job> JOBS=new WeakHashMap<>();
    public static boolean extract(ItemStack s){return s.is(ModItems.HERBAL_EXTRACT.get())||s.is(ModItems.WOODEN_HERBAL_EXTRACT.get());}
    public static boolean charge(ItemStack s){return s.is(ModItems.HERBAL_CHARGE.get())||s.is(ModItems.WOODEN_HERBAL_CHARGE.get());}
    public static boolean stateful(ItemStack s){return s.is(ModItems.SPHAGNUM_DRESSING.get())||s.is(ModItems.BURN_SALVE.get());}
    public static boolean ready(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBoolean(READY);}
    public static ItemStack prepared(ItemStack input){
        var s=input.copyWithCount(1);var n=s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        n.putBoolean(READY,true);s.set(DataComponents.CUSTOM_DATA,CustomData.of(n));return s;
    }
    public static boolean oral(HerbSpecies s){return s==HerbSpecies.WATER_MINT||s==HerbSpecies.MARSHMALLOW||s==HerbSpecies.WILLOW_BARK;}
    public static boolean vessel(ItemStack s){return s.is(Items.GLASS_BOTTLE)||s.is(ModItems.WOODEN_BOTTLE.get());}
    public static ItemStack pack(ItemStack powder,ItemStack bottle){
        if(!vessel(bottle))return ItemStack.EMPTY;
        var species=HerbSpecies.read(powder);
        if(!powder.is(ModItems.CRUSHED_HERBS.get())&&!(powder.is(ModItems.BOTANICAL_POWDER.get())&&oral(species)&&HerbSpecies.dry(powder)==HerbSpecies.DRY_SECONDS))return ItemStack.EMPTY;
        var out=new ItemStack(bottle.is(ModItems.WOODEN_BOTTLE.get())?ModItems.WOODEN_HERBAL_CHARGE.get():ModItems.HERBAL_CHARGE.get());
        if(powder.is(ModItems.BOTANICAL_POWDER.get()))HerbSpecies.write(out,species,HerbSpecies.DRY_SECONDS);
        return out;
    }
    /** Pure result; only the real timed operation below spends water and inputs. */
    public static ItemStack result(ItemStack in){
        if(charge(in)){
            var species=HerbSpecies.read(in);
            if(species!=HerbSpecies.LEGACY&&(!oral(species)||HerbSpecies.dry(in)!=HerbSpecies.DRY_SECONDS))return ItemStack.EMPTY;
            var out=new ItemStack(in.is(ModItems.WOODEN_HERBAL_CHARGE.get())?ModItems.WOODEN_HERBAL_EXTRACT.get():ModItems.HERBAL_EXTRACT.get());
            HerbSpecies.write(out,species,HerbSpecies.dry(in));return out;
        }
        if(stateful(in)&&!ready(in))return prepared(in);
        if(in.is(ModItems.UNSTERILE_FABRIC.get()))return new ItemStack(ModItems.STERILE_FABRIC.get());
        return ItemStack.EMPTY;
    }
    public static int waterMb(ItemStack in){return result(in).isEmpty()?0:in.is(ModItems.BURN_SALVE.get())?0:250;}
    public static boolean heat(BlockState state){
        var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String property;Object value;
        if(state.is(Blocks.CAMPFIRE)||state.is(Blocks.SOUL_CAMPFIRE)){property="lit";value=true;}
        else if(id.getNamespace().equals("worldlogic_thermal")&&id.getPath().equals("clay_hearth")){property="active";value=true;}
        else if(id.getNamespace().equals("worldlogic_thermal")&&Set.of("clay_brazier","stone_stove","brick_fireplace").contains(id.getPath())){property="phase";value=1;}
        else return false;
        return state.getValues().entrySet().stream().anyMatch(e->e.getKey().getName().equals(property)&&e.getValue().equals(value));
    }
    private static boolean eligible(ServerPlayer p,ServerLevel l,BlockPos pos){
        return WorldLogicBridge.active(p)&&WorldLogicBridge.canTreat(p)&&p.serverLevel()==l&&!p.isSprinting()&&!p.isUsingItem()&&!ClimbManager.active(p)&&!TreatmentManager.active(p)
            &&l.hasChunkAt(pos)&&l.mayInteract(p,pos)&&p.getAbilities().mayBuild&&p.distanceToSqr(Vec3.atCenterOf(pos))<=Math.pow(p.blockInteractionRange()+1,2)
            &&heat(l.getBlockState(pos))&&PhysicalFunction.canUse(BodyStates.get(p),WorldLogicBridge.armForHand(p,InteractionHand.MAIN_HAND),false)
            &&PhysicalFunction.canUse(BodyStates.get(p),WorldLogicBridge.armForHand(p,InteractionHand.OFF_HAND),false);
    }
    private static boolean waterAvailable(ServerPlayer p){return SurfaceWater.transactional()?SurfaceWater.preview(p,InteractionHand.OFF_HAND).isPresent():SurfaceWater.clean(p.getOffhandItem());}
    public static boolean active(ServerPlayer p){return JOBS.containsKey(p);}
    public static void cancel(ServerPlayer p){JOBS.remove(p);}
    public static boolean start(ServerPlayer p,BlockPos pos){
        var l=p.serverLevel();var held=p.getMainHandItem();
        if(active(p)||result(held).isEmpty()||!eligible(p,l,pos)||(waterMb(held)>0&&!waterAvailable(p)))return false;
        JOBS.put(p,new Job(l,pos.immutable(),held,held.copyWithCount(1),p.getOffhandItem().copy(),p.tickCount));return true;
    }
    private static void give(ServerPlayer p,ItemStack out){if(!p.getInventory().add(out))p.drop(out,false);p.getInventory().setChanged();}
    private static void say(ServerPlayer p,String key){if(p.connection!=null&&!(p instanceof net.neoforged.neoforge.common.util.FakePlayer))p.displayClientMessage(Component.translatable(key),true);}
    public static void tick(ServerPlayer p){
        var job=JOBS.get(p);if(job==null)return;
        var held=p.getMainHandItem();
        boolean water=waterMb(job.dose())>0;
        if(!eligible(p,job.level(),job.pos())||held!=job.held()||!ItemStack.isSameItemSameComponents(held,job.dose())
            ||(water&&(!ItemStack.matches(p.getOffhandItem(),job.water())||!waterAvailable(p)))){
            cancel(p);say(p,"message.traumacraft.preparation_cancel");return;
        }
        if(p.tickCount-job.start()<TICKS)return;
        JOBS.remove(p);var out=result(held);
        if(out.isEmpty()||(water&&!SurfaceWater.consumeClean(p,InteractionHand.OFF_HAND))){say(p,"message.traumacraft.preparation_cancel");return;}
        held.shrink(1);if(held.isEmpty())p.setItemInHand(InteractionHand.MAIN_HAND,out);else give(p,out);
        p.getInventory().setChanged();say(p,"message.traumacraft.preparation_done");
    }
    public static void right(PlayerInteractEvent.RightClickBlock e){
        if(e.isCanceled()||e.getHand()!=InteractionHand.MAIN_HAND||!e.getEntity().isShiftKeyDown()||result(e.getItemStack()).isEmpty())return;
        if(!heat(e.getLevel().getBlockState(e.getPos())))return;
        if(e.getEntity() instanceof ServerPlayer p)say(p,start(p,e.getPos())?"message.traumacraft.preparation_started":"message.traumacraft.preparation_rejected");
        e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
    }
    public static ItemStack emptyContainer(ItemStack dose){
        if(dose.is(ModItems.WOODEN_HERBAL_EXTRACT.get())||dose.is(ModItems.WOODEN_HEMOSTATIC_GEL.get()))return new ItemStack(ModItems.WOODEN_BOTTLE.get());
        if(dose.is(ModItems.HERBAL_EXTRACT.get())||dose.is(ModItems.HEMOSTATIC_GEL.get()))return new ItemStack(Items.GLASS_BOTTLE);
        if(dose.is(ModItems.BURN_SALVE.get()))return new ItemStack(Items.FLOWER_POT);
        return ItemStack.EMPTY;
    }
    public static void returnContainer(ServerPlayer p,ItemStack dose){
        var empty=emptyContainer(dose);if(!empty.isEmpty())give(p,empty);
    }
}
