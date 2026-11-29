package dev.minemods.primitive;
import dev.minemods.worldlogic.api.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.sounds.*;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import java.util.*;

public final class FractureApi {
    public static final WorldLogicCapabilities.Key<Contract> KEY=new WorldLogicCapabilities.Key<>(Primitive.key("tool_morphology"),1,Contract.class);
    public enum Outcome{STARTED,CHIP,CRACK,GLANCE,SHATTER,ASSEMBLED,REJECTED,LIMIT}
    public record Snapshot(FractureGeometry.Shape shape,FractureGeometry.Mesh mesh,FractureGeometry.Quality quality){}
    public interface Contract{
        Optional<Snapshot> inspect(ItemStack stack);
        Outcome start(ServerPlayer p,int rev,int face,FractureGeometry.V point,int angle);
        Outcome startDirected(ServerPlayer p,int rev,int face,FractureGeometry.V point,int angle,int azimuth);
        Outcome release(ServerPlayer p,int rev);
        Outcome assemble(ServerPlayer p,int rev);
        FractureGeometry.ToolQuality evaluate(FractureGeometry.Shape shape,FractureGeometry.ToolKind kind);
        Outcome assembleAs(ServerPlayer p,int rev,FractureGeometry.ToolKind kind);
    }
    private static final Contract CONTRACT=new Contract(){
        public Optional<Snapshot> inspect(ItemStack s){return FractureApi.inspect(s);}
        public Outcome start(ServerPlayer p,int r,int f,FractureGeometry.V v,int a){return FractureApi.start(p,r,f,v,a);}
        public Outcome startDirected(ServerPlayer p,int r,int f,FractureGeometry.V v,int a,int direction){return FractureApi.startDirected(p,r,f,v,a,direction);}
        public Outcome release(ServerPlayer p,int r){return FractureApi.release(p,r);}
        public Outcome assemble(ServerPlayer p,int r){return FractureApi.assemble(p,r);}
        public FractureGeometry.ToolQuality evaluate(FractureGeometry.Shape s,FractureGeometry.ToolKind k){return FractureGeometry.evaluate(s,k);}
        public Outcome assembleAs(ServerPlayer p,int r,FractureGeometry.ToolKind k){return FractureApi.assembleAs(p,r,k);}
    };
    private static final TagKey<Item> HAMMER=TagKey.create(Registries.ITEM,Primitive.key("knapping_hammers"));
    private static final TagKey<Item> BINDING=TagKey.create(Registries.ITEM,Primitive.key("bindings"));
    private record Pending(ItemStack blank,ItemStack hammer,net.minecraft.server.level.ServerLevel level,int revision,int face,FractureGeometry.V point,int angle,int azimuth,long tick){}
    private static final Map<ServerPlayer,Pending> PENDING=new WeakHashMap<>();
    private FractureApi(){}
    static void register(){
        WorldLogicCapabilities.register(KEY,2,Primitive.ID,CONTRACT);
        var items=new ArrayList<Item>();for(var source:StoneSource.values())items.add(Primitive.blank(source));
        for(var kind:FractureGeometry.ToolKind.values())items.add(Primitive.toolItem(kind));
        for(Item i:items)PhysicalMaterials.registerIndividualItemProvider(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i),FractureData::physical);
    }
    public static Optional<Snapshot> inspect(ItemStack stack){return FractureData.read(stack).map(s->new Snapshot(s,FractureGeometry.mesh(s),FractureGeometry.quality(s)));}
    public static boolean held(ItemStack main,ItemStack off){return Primitive.isBlank(main)&&main.getCount()==1&&off.is(HAMMER);}
    private static boolean eligible(ServerPlayer p){return p!=null&&p.serverLevel().getServer().isSameThread()&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!p.isUsingItem()&&held(p.getMainHandItem(),p.getOffhandItem());}
    private static Optional<FractureGeometry.Shape> current(ServerPlayer p,int rev){
        return FractureData.read(p.getMainHandItem()).filter(s->s.revision()==rev&&s.damage()<1000);
    }
    // Called by normal server inventory tick; only a genuinely new blank has no data. Invalid existing data is not regenerated.
    static void initialize(ItemStack stack,ServerPlayer p){
        if(!Primitive.isBlank(stack)||stack.getCount()!=1)return;
        var d=stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if(d!=null&&d.copyTag().contains(FractureData.KEY))return;
        FractureData.write(stack,FractureGeometry.fresh(p.getRandom().nextInt()));
    }
    static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        initialize(p.getMainHandItem(),p);
        var pending=PENDING.get(p);
        if(pending!=null&&(!eligible(p)||pending.blank!=p.getMainHandItem()||pending.hammer!=p.getOffhandItem()||pending.level!=p.serverLevel()||p.serverLevel().getGameTime()-pending.tick>60))PENDING.remove(p);
    }
    public static Outcome start(ServerPlayer p,int rev,int face,FractureGeometry.V point,int angle){
        return startInternal(p,rev,face,point,angle,-1);
    }
    public static Outcome startDirected(ServerPlayer p,int rev,int face,FractureGeometry.V point,int angle,int azimuth){
        if(azimuth<0||azimuth>=360)return Outcome.REJECTED;
        return startInternal(p,rev,face,point,angle,azimuth);
    }
    private static Outcome startInternal(ServerPlayer p,int rev,int face,FractureGeometry.V point,int angle,int azimuth){
        if(!eligible(p)||point==null||p.getCooldowns().isOnCooldown(Primitive.BLANK.get())||PENDING.containsKey(p)||angle<0||angle>85)return Outcome.REJECTED;
        var s=current(p,rev);if(s.isEmpty()||!FractureGeometry.validTarget(s.get(),face,point))return Outcome.REJECTED;
        if(s.get().cuts().size()>=FractureGeometry.MAX_CUTS||s.get().revision()>=128)return Outcome.LIMIT;
        PENDING.put(p,new Pending(p.getMainHandItem(),p.getOffhandItem(),p.serverLevel(),rev,face,point,angle,azimuth,p.serverLevel().getGameTime()));
        return Outcome.STARTED;
    }
    public static Outcome release(ServerPlayer p,int rev){
        if(p==null||!p.serverLevel().getServer().isSameThread())return Outcome.REJECTED;
        var hit=PENDING.remove(p);if(hit==null||!eligible(p)||hit.revision!=rev||hit.blank!=p.getMainHandItem()||hit.hammer!=p.getOffhandItem()||hit.level!=p.serverLevel())return Outcome.REJECTED;
        long elapsed=p.serverLevel().getGameTime()-hit.tick;if(elapsed<1||elapsed>60||p.getCooldowns().isOnCooldown(Primitive.BLANK.get()))return Outcome.REJECTED;
        var shape=current(p,rev);if(shape.isEmpty())return Outcome.REJECTED;
        double force=Math.min(1,elapsed/20d);
        var source=StoneSource.of(p.getMainHandItem());
        double factor=impactFactor(p.getOffhandItem(),force,source);
        if(!Double.isFinite(factor))return Outcome.REJECTED;
        var result=hit.azimuth<0?FractureGeometry.strike(shape.get(),hit.face,hit.point,force,hit.angle,factor):
            FractureGeometry.strikeDirected(shape.get(),hit.face,hit.point,force,hit.angle,hit.azimuth,factor);
        if(result.result()==FractureGeometry.Result.LIMIT)return Outcome.LIMIT;
        if(result.result()==FractureGeometry.Result.SHATTER)p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        else FractureData.write(p.getMainHandItem(),result.shape());
        int recovered=source==StoneSource.FLINT?FractureGeometry.recoverableFlakes(shape.get(),result):0;
        for(int i=0;i<recovered;i++){
            var flake=new ItemStack(Primitive.FLAKE.get());p.getInventory().add(flake);if(!flake.isEmpty())p.drop(flake,false);
        }
        p.getCooldowns().addCooldown(Primitive.BLANK.get(),5);
        WorldLogicApi.addExertion(p,.12+.5*force);
        p.swing(InteractionHand.OFF_HAND,true);
        var l=p.serverLevel();var position=p.position().add(0,1,0).add(p.getLookAngle().scale(.45));
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,source.input() instanceof BlockItem b?b.getBlock().defaultBlockState():Blocks.DEEPSLATE.defaultBlockState()),position.x,position.y,position.z,result.result()==FractureGeometry.Result.SHATTER?24:result.result()==FractureGeometry.Result.GLANCE?2:10,.13,.12,.13,.08);
        l.playSound(null,p.blockPosition(),result.result()==FractureGeometry.Result.SHATTER?SoundEvents.STONE_BREAK:result.result()==FractureGeometry.Result.CRACK?SoundEvents.DEEPSLATE_BREAK:SoundEvents.STONE_HIT,SoundSource.PLAYERS,.6F,(float)(1.4-.55*force));
        return Outcome.valueOf(result.result().name());
    }
    /** Shared estimate uses Core mass and contact-material hardness, with neutral unknown hardness. */
    public static double impactFactor(ItemStack tool,double force){return impactFactor(tool,force,StoneSource.FLINT);}
    static double impactFactor(ItemStack tool,double force,StoneSource source){
        if(!Double.isFinite(force)||force<0||force>1||tool.isEmpty())return Double.NaN;
        var hammer=PhysicalMaterials.itemResult(tool);var flint=PhysicalMaterials.itemResult(new ItemStack(Items.FLINT));
        if(!Double.isFinite(hammer.massKg())||hammer.massKg()<=0||!Double.isFinite(flint.massKg())||flint.massKg()<=0)return Double.NaN;
        // Core owns the SI input values; this is bounded gameplay conversion, not an absolute failure threshold.
        double energy=PhysicalMaterials.impactEnergyJ(Math.min(1.0,hammer.massKg()),4).orElse(0);
        double reference=PhysicalMaterials.impactEnergyJ(Math.min(1.0,flint.massKg()),4).orElse(1);
        var parts=source.parts(1);if(parts.isEmpty())return Double.NaN;
        var target=PhysicalMaterials.evaluate(new PhysicalMaterials.ObjectProfile(parts,PhysicalMaterials.Evidence.EXPLICIT),PhysicalMaterials.State.reference());
        double h=hardness(hammer),f=hardness(target),hardness=Double.isFinite(h)&&Double.isFinite(f)&&f>0?Math.max(.65,Math.min(1.25,h/f)):1;
        // Force is applied once in the geometry drive; do not also square the charged speed here.
        return Math.max(.65,Math.min(1.6,Math.sqrt(Math.max(.01,energy/reference))*hardness));
    }
    private static double hardness(PhysicalMaterials.Result result){
        double weighted=0,volume=0;
        for(var c:result.object().components()){
            var m=PhysicalMaterials.material(c.materialId());
            if(m.isEmpty()||!Double.isFinite(m.get().mohs()))continue;
            weighted+=c.volumeM3()*m.get().mohs();volume+=c.volumeM3();
        }
        return volume>0?weighted/volume:Double.NaN;
    }
    public static Outcome assemble(ServerPlayer p,int rev){return assembleAs(p,rev,FractureGeometry.ToolKind.PICKAXE);}
    public static Outcome assembleAs(ServerPlayer p,int rev,FractureGeometry.ToolKind kind){
        if(kind==null||!eligible(p)||PENDING.containsKey(p)||p.getCooldowns().isOnCooldown(Primitive.BLANK.get()))return Outcome.REJECTED;
        var s=current(p,rev);if(s.isEmpty()||!FractureGeometry.evaluate(s.get(),kind).usable())return Outcome.REJECTED;
        int handle=-1,binding=-1;
        var inv=p.getInventory();
        for(int i=0;i<36;i++){if(i==inv.selected)continue;var item=inv.getItem(i);
            if(handle<0&&item.is(Items.STICK))handle=i;
            else if(binding<0&&item.is(BINDING)&&!item.is(Items.STRING))binding=i;
        }
        if(handle<0||binding<0||handle==binding)return Outcome.REJECTED;
        var tool=FractureData.tool(s.get(),kind,StoneSource.of(p.getMainHandItem()),inv.getItem(binding));inv.getItem(handle).shrink(1);inv.getItem(binding).shrink(1);
        p.setItemInHand(InteractionHand.MAIN_HAND,tool);inv.setChanged();
        WorldLogicApi.addExertion(p,.3);
        return Outcome.ASSEMBLED;
    }
    static void cancel(ServerPlayer p){PENDING.remove(p);}
}
