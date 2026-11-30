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

/** Tracking-only S2C channel. UUID guards entity ID reuse; clients never issue action commands. */
public final class AnimationSync{
 private AnimationSync(){}
 record Wire(ResourceLocation channel,ResourceLocation clip,UUID token,int priority,int elapsed,int remaining){}
 record State(int entity,UUID uuid,ResourceLocation dimension,List<Wire> playbacks) implements CustomPacketPayload{
  State{playbacks=List.copyOf(playbacks);if(playbacks.size()>8)throw new IllegalArgumentException("Animation channel limit");Set<ResourceLocation> seen=new HashSet<>();for(var p:playbacks)if(!seen.add(p.channel))throw new IllegalArgumentException("Duplicate animation channel");}
  static final Type<State> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("worldlogic","animation"));
  public Type<State> type(){return TYPE;}
 }
 static final StreamCodec<RegistryFriendlyByteBuf,State> CODEC=StreamCodec.of((b,s)->{
  b.writeVarInt(s.entity);b.writeUUID(s.uuid);b.writeResourceLocation(s.dimension);b.writeVarInt(s.playbacks.size());
  for(var p:s.playbacks){b.writeResourceLocation(p.channel);b.writeResourceLocation(p.clip);b.writeUUID(p.token);b.writeVarInt(p.priority);b.writeVarInt(p.elapsed);b.writeVarInt(p.remaining);}
 },b->{
  int entity=b.readVarInt();UUID uuid=b.readUUID();ResourceLocation dimension=b.readResourceLocation();int count=b.readVarInt();
  if(count<0||count>8)throw new IllegalArgumentException("Animation channel count");
  List<Wire> layers=new ArrayList<>(count);
  for(int i=0;i<count;i++)layers.add(new Wire(b.readResourceLocation(),b.readResourceLocation(),b.readUUID(),b.readVarInt(),b.readVarInt(),b.readVarInt()));
  return new State(entity,uuid,dimension,layers);
 });
 private record Received(State state,long time){}
 private static final Map<UUID,Received> CLIENT=new LinkedHashMap<>();
 private static State state(LivingEntity e,long now){
  var layers=AnimationRuntime.serverPlaybacks(e,now).stream().map(p->new Wire(p.channel(),p.clip(),p.token(),p.priority(),(int)Math.min(Integer.MAX_VALUE,p.elapsedTicks()),(int)Math.max(0,p.remainingTicks()))).toList();
  return new State(e.getId(),e.getUUID(),e.level().dimension().location(),layers);
 }
 static void send(LivingEntity e,long now){PacketDistributor.sendToPlayersTrackingEntityAndSelf(e,state(e,now));}
 static void sendTo(ServerPlayer p,LivingEntity e,long now){PacketDistributor.sendToPlayer(p,state(e,now));}
 static synchronized void receive(State s,long now){
  CLIENT.entrySet().removeIf(x->x.getValue().state.dimension.equals(s.dimension)&&now-x.getValue().time>=x.getValue().state.playbacks.stream().mapToInt(Wire::remaining).max().orElse(0));
  if(s.playbacks.isEmpty()){var old=CLIENT.get(s.uuid);if(old!=null&&old.state.dimension.equals(s.dimension)&&old.state.entity==s.entity)CLIENT.remove(s.uuid);return;}
  if(s.playbacks.stream().anyMatch(p->p.remaining<1||p.remaining>1200||p.elapsed<0||p.priority<0||p.priority>100))return;
  if(CLIENT.size()>=4096&&!CLIENT.containsKey(s.uuid))CLIENT.remove(CLIENT.keySet().iterator().next());
  CLIENT.put(s.uuid,new Received(s,now));
 }
 public static synchronized List<Playback> clientPlaybacks(LivingEntity e){
  if(!e.level().isClientSide)return List.of();var r=CLIENT.get(e.getUUID());
  if(r==null||r.state.entity!=e.getId()||!r.state.dimension.equals(e.level().dimension().location()))return List.of();
  long dt=Math.max(0,e.level().getGameTime()-r.time);List<Playback> out=new ArrayList<>();
  for(var p:r.state.playbacks){long remaining=p.remaining-dt;if(remaining>0)out.add(new Playback(p.clip,p.token,p.priority,p.elapsed+dt,remaining,p.channel));}
  if(out.isEmpty())CLIENT.remove(e.getUUID());
  return List.copyOf(out);
 }
 public static synchronized Optional<Playback> client(LivingEntity e,float partialTick){return clientPlaybacks(e).stream().max(Comparator.comparingInt(Playback::priority));}
 static synchronized void clear(){CLIENT.clear();}
}
