package dev.minemods.excavation;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
final class StrikeNetwork {
    record Strike(BlockPos pos) implements CustomPacketPayload{
        static final Type<Strike> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Excavation.ID,"strike"));
        static final StreamCodec<ByteBuf,Strike> CODEC=StreamCodec.composite(BlockPos.STREAM_CODEC,Strike::pos,Strike::new);
        @Override public Type<Strike> type(){return TYPE;}
    }
    record MiningPose(int entityId,int ticks) implements CustomPacketPayload{
        static final Type<MiningPose> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(Excavation.ID,"mining_pose"));
        static final StreamCodec<ByteBuf,MiningPose> CODEC=StreamCodec.composite(
            net.minecraft.network.codec.ByteBufCodecs.VAR_INT,MiningPose::entityId,
            net.minecraft.network.codec.ByteBufCodecs.VAR_INT,MiningPose::ticks,MiningPose::new);
        @Override public Type<MiningPose> type(){return TYPE;}
    }
    static void animate(ServerPlayer player,int ticks){
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,new MiningPose(player.getId(),ticks));
    }
    private record Pending(BlockPos pos,net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,net.minecraft.world.item.ItemStack tool,net.minecraft.world.level.block.state.BlockState target,int impactTick){}
    private static final java.util.WeakHashMap<ServerPlayer,Pending> PENDING=new java.util.WeakHashMap<>();
    private static final java.util.WeakHashMap<ServerPlayer,Integer> LAST_REQUEST=new java.util.WeakHashMap<>();
    static boolean acceptRequestTick(ServerPlayer player){
        Integer last=LAST_REQUEST.put(player,player.tickCount);
        return last==null||last!=player.tickCount;
    }
    static void clearSession(ServerPlayer player){
        PENDING.remove(player);LAST_REQUEST.remove(player);Excavation.clearSession(player);
    }
    static void request(ServerPlayer player,BlockPos pos){
        if(!acceptRequestTick(player)||PENDING.containsKey(player))return;
        if(!player.getMainHandItem().is(net.minecraft.tags.ItemTags.PICKAXES)){Excavation.strike(player,pos);return;}
        int wait=Excavation.ticksUntilReady(player);
        if(wait>2||!Excavation.canWindup(player,pos))return;
        // Start a two-tick windup during the last two ticks of cooldown.
        // Steady-state first-to-last impact timing stays unchanged.
        PENDING.put(player,new Pending(pos.immutable(),player.serverLevel().dimension(),player.getMainHandItem(),player.serverLevel().getBlockState(pos),player.tickCount+2));
        animate(player,4);
    }
    static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer player))return;
        Pending p=PENDING.get(player);if(p==null)return;
        if(!player.isAlive()||!player.serverLevel().dimension().equals(p.dimension())||player.getMainHandItem()!=p.tool()||player.isUsingItem()){
            PENDING.remove(player);return;
        }
        if(player.tickCount<p.impactTick())return;
        PENDING.remove(player);
        // Full reach, current aim, protection, tool and energy checks at impact.
        if(player.serverLevel().hasChunkAt(p.pos())&&player.serverLevel().getBlockState(p.pos()).equals(p.target()))Excavation.strike(player,p.pos());
    }
    static void register(RegisterPayloadHandlersEvent event){
        var registrar=event.registrar("3");
        registrar.playToClient(MiningPose.TYPE,MiningPose.CODEC,(message,context)->
            context.enqueueWork(()->MiningAnimationClient.accept(message.entityId(),message.ticks())));
        registrar.playToServer(Strike.TYPE,Strike.CODEC,(message,context)->{
            if(context.player() instanceof ServerPlayer player)request(player,message.pos());
        });
    }
}
