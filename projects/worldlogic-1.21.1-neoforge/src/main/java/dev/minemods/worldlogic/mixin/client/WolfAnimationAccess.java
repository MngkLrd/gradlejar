package dev.minemods.worldlogic.mixin.client;
import net.minecraft.client.model.WolfModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(WolfModel.class)
public interface WolfAnimationAccess{
 @Accessor("head") ModelPart worldlogic$head();
 @Accessor("body") ModelPart worldlogic$body();
 @Accessor("tail") ModelPart worldlogic$tail();
 @Accessor("rightHindLeg") ModelPart worldlogic$rightHind();
 @Accessor("leftHindLeg") ModelPart worldlogic$leftHind();
 @Accessor("rightFrontLeg") ModelPart worldlogic$rightFront();
 @Accessor("leftFrontLeg") ModelPart worldlogic$leftFront();
}
