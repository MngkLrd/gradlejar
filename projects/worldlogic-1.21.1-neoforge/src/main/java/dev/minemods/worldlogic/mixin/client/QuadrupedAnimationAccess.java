package dev.minemods.worldlogic.mixin.client;
import net.minecraft.client.model.QuadrupedModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(QuadrupedModel.class)
public interface QuadrupedAnimationAccess{
 @Accessor("head") ModelPart worldlogic$head();
 @Accessor("body") ModelPart worldlogic$body();
 @Accessor("rightHindLeg") ModelPart worldlogic$rightHind();
 @Accessor("leftHindLeg") ModelPart worldlogic$leftHind();
 @Accessor("rightFrontLeg") ModelPart worldlogic$rightFront();
 @Accessor("leftFrontLeg") ModelPart worldlogic$leftFront();
}
