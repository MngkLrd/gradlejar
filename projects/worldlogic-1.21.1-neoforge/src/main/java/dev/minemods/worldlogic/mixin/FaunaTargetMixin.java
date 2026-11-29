package dev.minemods.worldlogic.mixin;
import dev.minemods.worldlogic.FaunaRuntime;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=Mob.class,remap=false)
public abstract class FaunaTargetMixin{
 @Inject(method="setTarget",at=@At("HEAD"),cancellable=true,remap=false)
 private void worldlogic$hungerTarget(LivingEntity target,CallbackInfo ci){if(FaunaRuntime.suppressTarget((Mob)(Object)this,target))ci.cancel();}
}
