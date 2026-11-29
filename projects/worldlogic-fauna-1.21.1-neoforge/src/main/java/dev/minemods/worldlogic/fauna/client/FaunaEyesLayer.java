package dev.minemods.worldlogic.fauna.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import dev.minemods.worldlogic.fauna.entity.WildSpeciesEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayerParent;
import net.minecraft.resources.ResourceLocation;

/** Dedicated eye pass. The base animal atlas never has to share UV space with the eyes. */
public final class FaunaEyesLayer extends RenderLayer<WildSpeciesEntity,FaunaModel> {
    private static final ResourceLocation EYES=ResourceLocation.fromNamespaceAndPath(
        FaunaSpecies.NAMESPACE,"textures/entity/eyes.png");

    public FaunaEyesLayer(RenderLayerParent<WildSpeciesEntity,FaunaModel> parent){super(parent);}

    @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,WildSpeciesEntity animal,
                                 float limbSwing,float limbSwingAmount,float partialTick,float ageInTicks,
                                 float netHeadYaw,float headPitch){
        VertexConsumer consumer=buffers.getBuffer(RenderType.entityCutoutNoCull(EYES));
        getParentModel().renderEyes(pose,consumer,light,OverlayTexture.NO_OVERLAY);
    }
}
