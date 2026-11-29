package dev.minemods.aquaculture.mixin;
import dev.minemods.aquaculture.AquaFishing;
import dev.minemods.aquaculture.Fish;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(FishingHook.class)
public abstract class FishingHookMixin {
 @Shadow private Entity hookedIn;
 @Inject(method="retrieve",at=@At("HEAD"),cancellable=true)
 private void worldlogic_aqua$retrieveRealFish(ItemStack rod,CallbackInfoReturnable<Integer> cir){
  FishingHook hook=(FishingHook)(Object)this;
  if(hookedIn instanceof Fish fish&&!hook.level().isClientSide&&AquaFishing.reelHooked(hook,fish)){hook.discard();cir.setReturnValue(3);}
 }
}
