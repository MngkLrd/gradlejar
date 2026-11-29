package dev.minemods.traumacraft.mixin;

import dev.minemods.traumacraft.health.BareHandMining;
import dev.minemods.traumacraft.integration.WorldLogicBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A real vanilla/NeoForge destruction only, never a BreakEvent permission probe or partial strike. */
@Mixin(ServerPlayerGameMode.class)
public abstract class BareHandMiningMixin {
    @Shadow @Final protected ServerPlayer player;
    @Unique private BlockState trauma$original;
    @Unique private BareHandMining.Hazard trauma$hazard=BareHandMining.Hazard.NONE;
    @Inject(method="destroyBlock",at=@At("HEAD"))
    private void trauma$beforeBreak(BlockPos pos,CallbackInfoReturnable<Boolean> cir){
        trauma$original=null;trauma$hazard=BareHandMining.Hazard.NONE;
        if(!WorldLogicBridge.active(player)||!player.getMainHandItem().isEmpty())return;
        var original=player.serverLevel().getBlockState(pos);
        if(original.getDestroySpeed(player.serverLevel(),pos)<0)return;
        trauma$hazard=BareHandMining.risk(original,player.getMainHandItem());
        if(trauma$hazard!=BareHandMining.Hazard.NONE)trauma$original=original;
    }
    @Inject(method="destroyBlock",at=@At("RETURN"))
    private void trauma$afterBreak(BlockPos pos,CallbackInfoReturnable<Boolean> cir){
        var old=trauma$original;var hazard=trauma$hazard;
        trauma$original=null;trauma$hazard=BareHandMining.Hazard.NONE;
        if(old==null||!cir.getReturnValueZ()||player.serverLevel().getBlockState(pos).getBlock()==old.getBlock())return;
        BareHandMining.completed(player,hazard);
    }
}
