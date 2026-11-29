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
    static void register(RegisterPayloadHandlersEvent event){
        var registrar=event.registrar("2");
        registrar.playToClient(MiningPose.TYPE,MiningPose.CODEC,(message,context)->
            context.enqueueWork(()->MiningAnimationClient.accept(message.entityId(),message.ticks())));
        registrar.playToServer(Strike.TYPE,Strike.CODEC,(message,context)->{
            if(context.player() instanceof ServerPlayer player)Excavation.strike(player,message.pos());
        });
    }
}
