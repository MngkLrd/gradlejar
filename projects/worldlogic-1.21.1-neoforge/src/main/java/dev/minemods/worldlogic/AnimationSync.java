package dev.minemods.worldlogic;
import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import dev.minemods.worldlogic.api.WorldLogicAnimations.Playback;

/** Tracking-only S2C channel. UUID guards entity ID reuse; no client action commands. */
public final class AnimationSync{
 private AnimationSync(){}
 record State(int entity,UUID uuid,ResourceLocation dimension,boolean active,ResourceLocation clip,UUID token,int priority,int elapsed,int remaining) implements CustomPacketPayload{
  static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("worldlogic","animation"));
  public Type<State> type(){return TYPE;}
 }
 static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=StreamCodec.of((b,s)->{
  b.writeVarInt(s.entity);b.writeUUID(s.uuid);b.writeResourceLocation(s.dimension);b.writeBoolean(s.active);
  if(s.active){b.writeResourceLocation(s.clip);b.writeUUID(s.token);b.writeVarInt(s.priority);b.writeVarInt(s.elapsed);b.writeVarInt(s.remaining);}
 },b->{int entity=b.readVarInt();UUID uuid=b.readUUID();ResourceLocation dimension=b.readResourceLocation();boolean active=b.readBoolean();return active?new State(entity,uuid,dimension,true,b.readResourceLocation(),b.readUUID(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt()):new State(entity,uuid,dimension,false,null,null,0,0,0);});
 private record Received(State state,long time){}
 private static final Map<UUID,Received> CLIENT=new LinkedHashMap<>();
 private static State state(LivingEntity e,AnimationRuntime.Action a,long now){
  return a==null?new State(e.getId(),e.getUUID(),e.level().dimension().location(),false,null,null,0,0,0):new State(e.getId(),e.getUUID(),e.level().dimension().location(),true,a.id(),a.token(),a.priority(),(int)Math.min(Integer.MAX_VALUE,Math.max(0,now-a.start())),(int)Math.max(0,a.end()-now));
 }
 static void send(LivingEntity e,AnimationRuntime.Action a,long now){PacketDistributor.sendToPlayersTrackingEntityAndSelf(e,state(e,a,now));}
 static void sendTo(ServerPlayer p,LivingEntity e,AnimationRuntime.Action a,long now){PacketDistributor.sendToPlayer(p,state(e,a,now));}
 static synchronized void receive(State s,long now){
  CLIENT.entrySet().removeIf(x->now-x.getValue().time>=x.getValue().state.remaining);
  if(!s.active){var old=CLIENT.get(s.uuid);if(old!=null&&old.state.dimension.equals(s.dimension)&&old.state.entity==s.entity)CLIENT.remove(s.uuid);return;}
  if(s.remaining<1||s.remaining>1200||s.elapsed<0||s.priority<0||s.priority>100)return;
  if(CLIENT.size()>=4096&&!CLIENT.containsKey(s.uuid))CLIENT.remove(CLIENT.keySet().iterator().next());
  CLIENT.put(s.uuid,new Received(s,now));
 }
 public static synchronized Optional<Playback> client(LivingEntity e,float partialTick){
  if(!e.level().isClientSide)return Optional.empty();var r=CLIENT.get(e.getUUID());if(r==null||r.state.entity!=e.getId()||!r.state.dimension.equals(e.level().dimension().location()))return Optional.empty();
  long dt=Math.max(0,e.level().getGameTime()-r.time);
  if(dt>=r.state.remaining){CLIENT.remove(e.getUUID());return Optional.empty();}
  return Optional.of(new Playback(r.state.clip,r.state.token,r.state.priority,r.state.elapsed+dt,r.state.remaining-dt));
 }
 static synchronized void clear(){CLIENT.clear();}
}
