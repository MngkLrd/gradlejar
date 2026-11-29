package dev.minemods.excavation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
/** Click or hold: one request per client tick; server remains sole strike cadence authority. */
@EventBusSubscriber(modid=Excavation.ID,value=Dist.CLIENT)
public final class StrikeClient {
    private static java.lang.ref.WeakReference<LocalPlayer> owner=new java.lang.ref.WeakReference<>(null);
    private static java.lang.ref.WeakReference<net.minecraft.client.multiplayer.ClientLevel> world=new java.lang.ref.WeakReference<>(null);
    private static int lastTick=Integer.MIN_VALUE;
    private static BlockPos lastTarget;
    private static boolean active(Minecraft mc){
        if(mc.player!=owner.get()||mc.level!=world.get()){
            owner=new java.lang.ref.WeakReference<>(mc.player);world=new java.lang.ref.WeakReference<>(mc.level);
            lastTick=Integer.MIN_VALUE;lastTarget=null;
        }
        return mc.player!=null&&mc.level!=null&&mc.gameMode!=null&&mc.screen==null
            &&!mc.player.isCreative()&&!mc.player.isSpectator()&&!mc.player.isUsingItem();
    }
    private static BlockHitResult target(Minecraft mc){
        if(mc.hitResult==null)return null;
        if(lastTarget!=null&&mc.level.hasChunkAt(lastTarget)&&mc.level.getBlockState(lastTarget).getBlock() instanceof ChipBlock&&Excavation.intercept(mc.level.getBlockState(lastTarget),mc.player.getMainHandItem())){
            var entry=Excavation.retainedEntry(mc.player,lastTarget,mc.hitResult);
            if(entry.isPresent())return new BlockHitResult(entry.get(),net.minecraft.core.Direction.UP,lastTarget,false);
        }
        if(!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK||!Excavation.intercept(mc.level.getBlockState(hit.getBlockPos()),mc.player.getMainHandItem()))return null;
        return hit;
    }
    private static void request(Minecraft mc,BlockHitResult hit){
        if(lastTick==mc.player.tickCount)return;
        if(!hit.getBlockPos().equals(lastTarget)){mc.gameMode.stopDestroyBlock();lastTarget=hit.getBlockPos().immutable();}
        lastTick=mc.player.tickCount;
        PacketDistributor.sendToServer(new StrikeNetwork.Strike(hit.getBlockPos()));
    }
    @SubscribeEvent public static void onAttack(InputEvent.InteractionKeyMappingTriggered event){
        if(!event.isAttack())return;
        var mc=Minecraft.getInstance();
        if(!active(mc))return;
        var hit=target(mc);if(hit==null)return;
        event.setCanceled(true);event.setSwingHand(false);
        request(mc,hit);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        if(!active(mc)||!mc.options.keyAttack.isDown()){lastTarget=null;return;}
        var hit=target(mc);
        if(hit==null){lastTarget=null;return;}
        request(mc,hit);
    }
}
