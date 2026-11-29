package dev.minemods.excavation;
import java.util.*;
import java.util.function.Supplier;
import dev.minemods.worldlogic.api.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.registries.*;

@Mod(Excavation.ID)
public final class Excavation {
    public static final String ID="worldlogicexcavation";
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES=DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE,ID);
    private record Permit(ServerPlayer player,BlockPos pos){}
    private static final ThreadLocal<Permit> BREAK=new ThreadLocal<>(), CLICK=new ThreadLocal<>();
    private record Cadence(int lastTick,int gap){}
    private static final Map<ServerPlayer,Cadence> LAST=new WeakHashMap<>();
    private record Retained(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,BlockPos pos){}
    private static final Map<ServerPlayer,Retained> LAST_TARGET=new WeakHashMap<>();
    static final Supplier<BlockEntityType<ChipProgress>> PROGRESS=ENTITIES.register("fracture",()->BlockEntityType.Builder.of(ChipProgress::new,Catalog.CHIPS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    static {
        for(var spec:Catalog.DATA.specs()){
            Catalog.CHIPS.put(spec.key(),BLOCKS.register("chipped_"+spec.key(),()->new ChipBlock(
                chipProperties(spec),spec)));
        }
        for(var family:Catalog.DATA.families()){
            Map<Integer,DeferredItem<Item>> items=new LinkedHashMap<>();
            for(int units:new int[]{1,4,9})items.put(units,ITEMS.register(Catalog.size(units)+"_"+family.id()+"_fragment",()->new Item(new Item.Properties())));
            Catalog.FRAGMENTS.put(family.id(),items);
        }
    }
    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties chipProperties(Catalog.Spec spec){
        // Core's completed-mining debit reads the actual broken state's hardness.
        // Match the source instead of charging a fixed generic proxy hardness.
        var original=spec.original();
        if(original.isAir())throw new IllegalStateException("Missing excavation source "+spec.source());
        float hardness=original.getDestroySpeed(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,BlockPos.ZERO);
        var p=net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().strength(hardness,original.getBlock().getExplosionResistance())
            .sound(original.getSoundType()).noOcclusion().dynamicShape();
        return original.requiresCorrectToolForDrops()?p.requiresCorrectToolForDrops():p;
    }
    static final DeferredItem<Item> COPPER_NUGGET=ITEMS.register("copper_nugget",()->new Item(new Item.Properties()));
    public Excavation(IEventBus modBus){
        BLOCKS.register(modBus);ITEMS.register(modBus);ENTITIES.register(modBus);
        modBus.addListener(StrikeNetwork::register);modBus.addListener(Excavation::setup);modBus.addListener(Excavation::creative);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,Excavation::guardBreak);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,Excavation::guardClick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,Excavation::guardFinalDrops);
        NeoForge.EVENT_BUS.addListener(ExcavationQA::register);
        NeoForge.EVENT_BUS.addListener(StrikeNetwork::tick);
        NeoForge.EVENT_BUS.addListener(Excavation::logout);
        NeoForge.EVENT_BUS.addListener(Excavation::dimensionChanged);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,ExcavationQA::observeBreak);
    }
    private static void setup(FMLCommonSetupEvent event){
        event.enqueueWork(()->{
            ExcavationApi.register();
            ExcavationAnimationBridge.register();
            verifyMineralProducts();
            for(var f:Catalog.DATA.families()){
                // Ancient debris is not refined scrap; do not copy refined physical properties.
                if(f.id().equals("ancient_debris"))continue;
                String reference=f.texture().startsWith("worldlogic:item/")?"worldlogic:"+f.id():
                    f.id().equals("iron")?"minecraft:raw_iron":f.id().equals("gold")?"minecraft:raw_gold":
                    f.id().equals("copper")?"minecraft:raw_copper":f.product();
                Item sample=BuiltInRegistries.ITEM.get(ResourceLocation.parse(reference));
                if(sample==Items.AIR)continue;
                var profile=PhysicalMaterials.item(new ItemStack(sample));
                if(profile.evidence()==PhysicalMaterials.Evidence.UNKNOWN||profile.components().isEmpty())continue;
                for(var entry:Catalog.FRAGMENTS.get(f.id()).entrySet()){
                    double scale=entry.getKey()/9.0;
                    var components=profile.components().stream().map(c->new PhysicalMaterials.Component(c.materialId(),c.volumeM3()*scale)).toList();
                    PhysicalMaterials.registerObject(PhysicalMaterials.Domain.ITEM,BuiltInRegistries.ITEM.getKey(entry.getValue().get()),components);
                }
            }
        });
    }
    // Recipes are generated from the stable catalog; fail explicitly if Core's canonical destinations change.
    static void verifyMineralProducts(){
        var core=WorldLogicCapabilities.find(WorldLogicExcavation.KEY,1).orElseThrow(()->new IllegalStateException("Core excavation API v1 rev1 required"));
        for(var spec:Catalog.DATA.specs()){
            if(!spec.coreMineral())continue;
            var family=Catalog.DATA.families().stream().filter(f->f.id().equals(spec.family())).findFirst().orElseThrow();
            var mapped=core.mineralProduct(spec.original()).orElseThrow(()->new IllegalStateException("Core mineral mapping missing: "+spec.source()));
            if(!BuiltInRegistries.ITEM.getKey(mapped.specimen()).equals(ResourceLocation.parse("worldlogic:"+family.id()))
                ||!BuiltInRegistries.ITEM.getKey(mapped.product()).equals(ResourceLocation.parse(family.product()))
                ||mapped.refined()!=family.processing().equals("metal"))throw new IllegalStateException("Core mineral recipe mismatch: "+spec.source());
        }
    }
    private static void creative(BuildCreativeModeTabContentsEvent event){
        if(!event.getTabKey().equals(CreativeModeTabs.INGREDIENTS))return;
        for(var family:Catalog.FRAGMENTS.values())for(var item:family.values())event.accept(item.get());
        event.accept(COPPER_NUGGET.get());
    }
    static boolean target(BlockState state){return Catalog.spec(state)!=null;}
    static boolean intercept(BlockState state,ItemStack tool){
        var spec=Catalog.spec(state);
        return spec!=null&&(!spec.soil()||state.getBlock() instanceof ChipBlock||tool.is(ItemTags.SHOVELS));
    }
    private static boolean allowed(Permit permit,net.minecraft.world.entity.player.Player p,BlockPos pos){
        return permit!=null&&permit.player()==p&&permit.pos().equals(pos);
    }
    private static void guardClick(PlayerInteractEvent.LeftClickBlock event){
        if(event.getEntity().isCreative()||event.getEntity().isSpectator()||!intercept(event.getLevel().getBlockState(event.getPos()),event.getEntity().getMainHandItem()))return;
        if(!allowed(CLICK.get(),event.getEntity(),event.getPos()))event.setCanceled(true);
    }
    private static void guardBreak(BlockEvent.BreakEvent event){
        if(event.getPlayer().isCreative()||event.getPlayer().isSpectator()||!intercept(event.getState(),event.getPlayer().getMainHandItem()))return;
        if(!allowed(BREAK.get(),event.getPlayer(),event.getPos()))event.setCanceled(true);
    }
    private static void guardFinalDrops(BlockDropsEvent event){
        var permit=BREAK.get();
        if(permit==null||event.getBreaker()!=permit.player()||!event.getPos().equals(permit.pos()))return;
        if(!target(event.getState()))return;
        event.getDrops().clear();event.setDroppedExperience(0);
    }
    static Optional<FractureMath.Timing> timing(ServerPlayer player,BlockPos pos){
        ServerLevel level=(ServerLevel)player.level();
        if(!level.getServer().isSameThread()||level.isOutsideBuildHeight(pos)||!level.hasChunkAt(pos))return Optional.empty();
        var spec=Catalog.spec(level.getBlockState(pos));if(spec==null)return Optional.empty();
        var original=spec.original();var tool=player.getMainHandItem();
        if(!suitable(spec,original,tool))return Optional.empty();
        var core=WorldLogicCapabilities.find(WorldLogicExcavation.KEY,1).orElse(null);
        if(core==null)return Optional.empty();
        var inspected=core.inspectOriginal(level,pos,original,tool).orElse(null);
        if(inspected==null||!inspected.toolSuitableForDrops()||inspected.kind()!=(spec.soil()?WorldLogicExcavation.Kind.SOIL:WorldLogicExcavation.Kind.ROCK_OR_ORE))return Optional.empty();
        return timingFrom(player,pos,spec,original,tool,inspected);
    }
    private static Optional<FractureMath.Timing> timingFrom(ServerPlayer player,BlockPos pos,Catalog.Spec spec,BlockState original,ItemStack tool,WorldLogicExcavation.Target inspected){
        ServerLevel level=player.serverLevel();
        float speed=tool.getDestroySpeed(original),hardness=inspected.vanillaResistance();
        float progress=original.getDestroyProgress(player,level,pos);
        if(hardness<0||!Float.isFinite(hardness)||!Float.isFinite(progress)||progress<=0||!Float.isFinite(speed)||speed<=0)return Optional.empty();
        return Optional.of(FractureMath.timing(progress,speed,hardness,spec.ore(),spec.soil()));
    }
    private static boolean suitable(Catalog.Spec spec,BlockState original,ItemStack tool){
        if(original.isAir()||!original.is(spec.soil()?BlockTags.MINEABLE_WITH_SHOVEL:BlockTags.MINEABLE_WITH_PICKAXE))return false;
        // Hands and non-shovel tools retain the slow vanilla soil path, avoiding a progression dead end.
        return (spec.soil()?tool.is(ItemTags.SHOVELS):tool.is(ItemTags.PICKAXES))&&(!original.requiresCorrectToolForDrops()||tool.isCorrectToolForDrops(original));
    }
    private static ExcavationApi.Result reject(ExcavationApi.Status status,ServerLevel l,BlockPos pos){
        return new ExcavationApi.Result(status,0,inspect(l,pos));
    }
    static Optional<ExcavationApi.Snapshot> inspect(ServerLevel level,BlockPos pos){
        if(!level.getServer().isSameThread()||level.isOutsideBuildHeight(pos)||!level.hasChunkAt(pos))return Optional.empty();
        var state=level.getBlockState(pos);var spec=Catalog.spec(state);if(spec==null)return Optional.empty();
        if(state.getBlock() instanceof ChipBlock){
            if(!(level.getBlockEntity(pos) instanceof ChipProgress p)||p.read()==null)return Optional.empty();
            var f=p.read();return Optional.of(new ExcavationApi.Snapshot(ResourceLocation.parse(spec.source()),f.work(),f.key(),spec.ore()?9-f.extracted():0,p.energy(),f.geometryKey()));
        }
        return Optional.of(new ExcavationApi.Snapshot(ResourceLocation.parse(spec.source()),0,0,spec.ore()?9:0,Double.NaN));
    }
    private record ContactSample(StrikePhysics.Contact shape,double energy){}
    private static ContactSample contact(WorldLogicExcavation.Contract core,ServerPlayer player,ItemStack tool,WorldLogicExcavation.Target target,Direction face){
        var result=PhysicalMaterials.itemResult(tool);var parts=result.object().components();
        int index=-1;double best=-1;
        for(int i=0;i<parts.size();i++){
            double mohs=PhysicalMaterials.material(parts.get(i).materialId()).map(PhysicalMaterials.MaterialProfile::mohs).orElse(Double.NaN);
            if(Double.isFinite(mohs)&&mohs>best){best=mohs;index=i;}
        }
        double rock=0,volume=0;
        for(var c:target.constituents()){
            double m=c.material().mohs(),v=c.component().volumeM3();
            if(Double.isFinite(m)&&m>0&&Double.isFinite(v)&&v>0){rock+=m*v;volume+=v;}
        }
        var view=player.getViewVector(1);
        double cosine=Math.abs(view.x*face.getStepX()+view.y*face.getStepY()+view.z*face.getStepZ());
        double efficiency=WorldLogicApi.exertionFactors(player).mining();
        var shape=StrikePhysics.contact(cosine,efficiency,index<0?Double.NaN:best,volume>0?rock/volume:Double.NaN);
        double energy=index<0||!Double.isFinite(result.massKg())||result.massKg()<=0?Double.NaN:
            core.strike(tool,index,.00015,Math.min(3,result.massKg()),shape.normalSpeedMps()).map(WorldLogicExcavation.Strike::incidentEnergyPerAreaJm2).orElse(Double.NaN);
        return new ContactSample(shape,energy);
    }
    static ExcavationApi.Result strike(ServerPlayer player,BlockPos pos){
        ServerLevel level=(ServerLevel)player.level();
        if(!level.getServer().isSameThread())throw new IllegalStateException("Server thread required");
        if(level.isOutsideBuildHeight(pos)||!level.hasChunkAt(pos)||!player.isAlive()||player.isCreative()||player.isSpectator()||player.isUsingItem()||!player.mayBuild()||!level.mayInteract(player,pos))return reject(ExcavationApi.Status.DENIED,level,pos);
        Cadence last=LAST.get(player);
        if(last!=null&&player.tickCount>=last.lastTick()&&player.tickCount-last.lastTick()<last.gap())return reject(ExcavationApi.Status.COOLDOWN,level,pos);
        var aimed=aimedHit(player,pos);
        if(aimed.isEmpty())return reject(ExcavationApi.Status.DENIED,level,pos);
        var bh=aimed.get();
        BlockState state=level.getBlockState(pos);
        Catalog.Spec spec=Catalog.spec(state);if(spec==null)return reject(ExcavationApi.Status.NOT_TARGET,level,pos);
        ItemStack tool=player.getMainHandItem();
        var core=WorldLogicCapabilities.find(WorldLogicExcavation.KEY,1).orElse(null);
        if(core==null)return reject(ExcavationApi.Status.CORE_UNAVAILABLE,level,pos);
        BlockState original=spec.original();
        if(!suitable(spec,original,tool))
            return reject(ExcavationApi.Status.WRONG_TOOL,level,pos);
        boolean chipped=state.getBlock() instanceof ChipBlock;
        var inspected=core.inspectOriginal(level,pos,original,tool).orElse(null);
        if(inspected==null||inspected.kind()!=(spec.soil()?WorldLogicExcavation.Kind.SOIL:WorldLogicExcavation.Kind.ROCK_OR_ORE)||!inspected.toolSuitableForDrops())return reject(ExcavationApi.Status.WRONG_TOOL,level,pos);
        var timing=timingFrom(player,pos,spec,original,tool,inspected).orElse(null);
        if(timing==null)return reject(ExcavationApi.Status.WRONG_TOOL,level,pos);
        int required=timing.hits();

        // When the ray strikes an interior shoulder, keep cutting from the actual entry face.
        Direction face=entryFace(player,pos,bh.getDirection());
        var location=bh.getLocation();
        int u=texel(face.getAxis()==Direction.Axis.X?location.z-pos.getZ():location.x-pos.getX());
        int v=texel(face.getAxis()==Direction.Axis.Y?location.z-pos.getZ():location.y-pos.getY());
        FractureMath.State old;
        if(chipped){
            if(!(level.getBlockEntity(pos) instanceof ChipProgress p)||p.read()==null)return reject(ExcavationApi.Status.INVALID_STATE,level,pos);
            old=p.read();
        }else old=new FractureMath.State(0,0,0);
        var contact=contact(core,player,tool,inspected,face);
        var fabric=spec.soil()?NotchGeometry.Fabric.SOIL:RockFabric.from(inspected);
        var plan=FractureMath.strike(old,required,face.ordinal(),u,v,spec.ore(),pos.hashCode(),contact.shape(),fabric);
        var permit=new Permit(player,pos.immutable());
        CLICK.set(permit);
        boolean permitted;
        try{permitted=!NeoForge.EVENT_BUS.post(new PlayerInteractEvent.LeftClickBlock(player,pos,face,PlayerInteractEvent.LeftClickBlock.Action.START)).isCanceled();}
        finally{CLICK.remove();}
        if(!permitted||!level.getBlockState(pos).equals(state))return reject(ExcavationApi.Status.DENIED,level,pos);
        double energy=contact.energy();
        if(plan.complete()){
            // Single-click fast blocks can finish from their original state.
            // Soil uses original vanilla loot (grass->dirt, clay balls, Silk Touch, etc.).
            // The scoped BlockDropsEvent suppresses the engine's original/proxy loot exactly once.
            List<ItemStack> soilDrops=spec.soil()?Block.getDrops(original,level,pos,null,player,tool):List.of();
            BREAK.set(permit);
            boolean broke;
            try{broke=player.gameMode.destroyBlock(pos);}
            finally{BREAK.remove();}
            if(!broke||level.getBlockState(pos).getBlock()==state.getBlock())return reject(ExcavationApi.Status.DENIED,level,pos);
            if(spec.ore())emit(level,pos,spec,plan.units());
            else if(spec.soil())for(var stack:soilDrops)Block.popResource(level,pos,stack);
            else{
                Item item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(spec.drop()));
                if(item!=Items.AIR)Block.popResource(level,pos,new ItemStack(item));
            }
        }else{
            // Core marks the scoped event as protection-only; no debit or mutation in Core.
            BREAK.set(permit);
            try{permitted=core.checkProtection(level,player,pos,state);}
            finally{BREAK.remove();}
            if(!permitted||!level.getBlockState(pos).equals(state))return reject(ExcavationApi.Status.DENIED,level,pos);
            if(!chipped&&!level.setBlock(pos,Catalog.CHIPS.get(spec.key()).get().defaultBlockState(),Block.UPDATE_ALL))return reject(ExcavationApi.Status.INVALID_STATE,level,pos);
            if(!(level.getBlockEntity(pos) instanceof ChipProgress progress)){
                if(!chipped)level.setBlock(pos,state,Block.UPDATE_ALL);
                return reject(ExcavationApi.Status.INVALID_STATE,level,pos);
            }
            progress.write(plan,energy);
            if(spec.ore())emit(level,pos,spec,plan.units());
            tool.hurtAndBreak(1,player,EquipmentSlot.MAINHAND);
            // Accepted intermediate effort only. Core charges the successful final break itself.
            WorldLogicApi.addExertion(player,intermediateEffort(inspected.vanillaResistance(),required));
        }
        int gap=plan.complete()?1:timing.gapAfter(FractureMath.acceptedIndex(old,timing));
        LAST.put(player,new Cadence(player.tickCount,gap));
        if(plan.complete())LAST_TARGET.remove(player);else LAST_TARGET.put(player,new Retained(level.dimension(),pos.immutable()));
        player.swing(InteractionHand.MAIN_HAND,true);
        MiningEffects.emit(level,pos,location,face,original,spec,fabric,plan.complete());
        return new ExcavationApi.Result(plan.complete()?ExcavationApi.Status.BROKEN:ExcavationApi.Status.ACCEPTED,plan.units(),inspect(level,pos));
    }
    static int ticksUntilReady(ServerPlayer player){
        Cadence last=LAST.get(player);
        return last==null||player.tickCount<last.lastTick()?0:Math.max(0,last.gap()-(player.tickCount-last.lastTick()));
    }
    /** Continue the last damaged target only when its original cube is crossed before any real hit.
     * Never reach through a nearer obstruction, and never select an untouched block by this fallback. */
    static Optional<Vec3> retainedEntry(net.minecraft.world.entity.player.Player player,BlockPos pos,HitResult real){
        var eye=player.getEyePosition();var end=eye.add(player.getViewVector(1).scale(player.blockInteractionRange()));
        var entry=new AABB(pos).clip(eye,end);
        if(entry.isEmpty())return Optional.empty();
        if(real.getType()!=HitResult.Type.MISS&&eye.distanceToSqr(real.getLocation())+1e-7<eye.distanceToSqr(entry.get()))return Optional.empty();
        return entry;
    }
    static Optional<BlockHitResult> aimedHit(ServerPlayer player,BlockPos pos){
        HitResult hit=player.pick(player.blockInteractionRange(),1f,false);
        if(hit instanceof BlockHitResult b&&hit.getType()==HitResult.Type.BLOCK&&b.getBlockPos().equals(pos))return Optional.of(b);
        if(!hasRetainedTarget(player,pos)||!player.serverLevel().hasChunkAt(pos)||!(player.serverLevel().getBlockState(pos).getBlock() instanceof ChipBlock))return Optional.empty();
        return retainedEntry(player,pos,hit).map(v->new BlockHitResult(v,entryFace(player,pos,Direction.UP),pos,false));
    }
    static boolean canWindup(ServerPlayer player,BlockPos pos){
        var l=player.serverLevel();
        return !l.isOutsideBuildHeight(pos)&&l.hasChunkAt(pos)&&player.isAlive()&&!player.isCreative()&&!player.isSpectator()&&!player.isUsingItem()&&player.mayBuild()&&l.mayInteract(player,pos)&&aimedHit(player,pos).isPresent()&&timing(player,pos).isPresent();
    }
    private static int texel(double local){return Math.max(0,Math.min(15,(int)Math.floor(local*16)));}
    private static Direction entryFace(ServerPlayer p,BlockPos pos,Direction fallback){
        var eye=p.getEyePosition();
        var end=eye.add(p.getViewVector(1).scale(p.blockInteractionRange()));
        var entry=new AABB(pos).clip(eye,end);
        if(entry.isEmpty())return fallback;
        var v=entry.get();double x=v.x-pos.getX(),y=v.y-pos.getY(),z=v.z-pos.getZ();
        double[] d={Math.abs(y),Math.abs(y-1),Math.abs(z),Math.abs(z-1),Math.abs(x),Math.abs(x-1)};
        int best=0;for(int i=1;i<6;i++)if(d[i]<d[best])best=i;
        return Direction.values()[best];
    }
    private static void emit(ServerLevel level,BlockPos pos,Catalog.Spec spec,int units){
        // No normal ore loot or Fortune/Silk Touch duplicate; every emitted piece spends the same reserve.
        if(units==9){Block.popResource(level,pos,Catalog.fragment(spec.family(),9,1));return;}
        if(units>=4){Block.popResource(level,pos,Catalog.fragment(spec.family(),4,units/4));units%=4;}
        if(units>0)Block.popResource(level,pos,Catalog.fragment(spec.family(),1,units));
    }
    static double intermediateEffort(float hardness,int hits){return Math.min(5,.6+hardness*.5)/Math.max(1,hits);}
    static boolean hasRetainedTarget(ServerPlayer p,BlockPos pos){
        Retained r=LAST_TARGET.get(p);return r!=null&&r.dimension().equals(p.serverLevel().dimension())&&r.pos().equals(pos);
    }
    static void clearSession(ServerPlayer p){LAST.remove(p);LAST_TARGET.remove(p);}
    private static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p)StrikeNetwork.clearSession(p);
    }
    private static void dimensionChanged(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer p)StrikeNetwork.clearSession(p);
    }
    static void qaReset(ServerPlayer p){LAST.remove(p);}
}
