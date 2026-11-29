package dev.minemods.primitive;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
final class FractureNetwork {
    record Action(int op,int revision,int face,int x,int y,int z,int angle,int azimuth) implements CustomPacketPayload{
        static final Type<Action> TYPE=new Type<>(Primitive.key("fracture_action"));
        static final StreamCodec<ByteBuf,Action> CODEC=StreamCodec.of((buf,a)->{
            buf.writeInt(a.op);buf.writeInt(a.revision);buf.writeInt(a.face);buf.writeInt(a.x);buf.writeInt(a.y);buf.writeInt(a.z);buf.writeInt(a.angle);buf.writeInt(a.azimuth);
        },buf->new Action(buf.readInt(),buf.readInt(),buf.readInt(),buf.readInt(),buf.readInt(),buf.readInt(),buf.readInt(),buf.readInt()));
        public Type<Action> type(){return TYPE;}
    }
    record Feedback(int op,int outcome,int revision) implements CustomPacketPayload{
        static final Type<Feedback> TYPE=new Type<>(Primitive.key("fracture_feedback"));
        static final StreamCodec<ByteBuf,Feedback> CODEC=StreamCodec.of((buf,a)->{buf.writeInt(a.op);buf.writeInt(a.outcome);buf.writeInt(a.revision);},buf->new Feedback(buf.readInt(),buf.readInt(),buf.readInt()));
        public Type<Feedback> type(){return TYPE;}
    }
    private record Rate(long tick,int count){}
    private static final java.util.WeakHashMap<ServerPlayer,Rate> RATE=new java.util.WeakHashMap<>();
    static void register(RegisterPayloadHandlersEvent event){
        var registrar=event.registrar("3");
        registrar.playToClient(Feedback.TYPE,Feedback.CODEC,(message,context)->context.enqueueWork(()->FractureClient.feedback(message)));
        registrar.playToServer(Action.TYPE,Action.CODEC,(a,context)->{
            context.enqueueWork(()->{
                if(!(context.player() instanceof ServerPlayer p))return;
                long tick=p.serverLevel().getGameTime();var prior=RATE.get(p);
                int count=prior!=null&&prior.tick==tick?prior.count+1:1;
                if(count>4)return;RATE.put(p,new Rate(tick,count));
                if(a.op==3){FractureApi.cancel(p);return;}
                if(a.revision<0||a.revision>128||Math.abs((long)a.x)>4096||Math.abs((long)a.y)>4096||Math.abs((long)a.z)>4096)return;
                var outcome=switch(a.op){
                    case 0->FractureApi.startDirected(p,a.revision,a.face,new FractureGeometry.V(a.x/4096d,a.y/4096d,a.z/4096d),a.angle,a.azimuth);
                    case 1->FractureApi.release(p,a.revision);
                    case 2->a.face>=0&&a.face<FractureGeometry.ToolKind.values().length?FractureApi.assembleAs(p,a.revision,FractureGeometry.ToolKind.values()[a.face]):FractureApi.Outcome.REJECTED;
                    default->FractureApi.Outcome.REJECTED;
                };
                int revision=FractureData.read(p.getMainHandItem()).map(FractureGeometry.Shape::revision).orElse(-1);
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,new Feedback(a.op,outcome.ordinal(),revision));
                if(outcome!=FractureApi.Outcome.STARTED)p.displayClientMessage(Component.translatable("worldlogicprimitive.fracture."+outcome.name().toLowerCase(java.util.Locale.ROOT)),true);
            });
        });
    }
}
