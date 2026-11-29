package dev.minemods.worldlogic.fauna.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import net.minecraft.client.model.AgeableHierarchicalModel;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.LayerDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.function.Function;

/** Front-facing eye pass for vanilla land animals. Eye parts follow the vanilla head pose. */
public final class VanillaAnimalEyesLayer<T extends LivingEntity,M extends EntityModel<T>> extends RenderLayer<T,M> {
    private static final ResourceLocation EYES=ResourceLocation.fromNamespaceAndPath(
        FaunaSpecies.NAMESPACE,"textures/entity/eyes.png");
    private final Function<M,List<ModelPart>> headChain;
    private final ModelPart leftEye,rightEye;

    public record EyeLayout(float leftX,float rightX,float y,float z) {
        public static EyeLayout front(float separation,float eyeY,float frontZ){
            return new EyeLayout(-separation-.5f,separation-.5f,eyeY-.5f,frontZ-1f);
        }
        public static EyeLayout sides(float halfWidth,float eyeY,float centerZ){
            return new EyeLayout(-halfWidth-1f,halfWidth,eyeY-.5f,centerZ-.5f);
        }
    }

    public VanillaAnimalEyesLayer(RenderLayerParent<T,M> parent,Function<M,List<ModelPart>> headChain,EyeLayout layout){
        super(parent);
        this.headChain=headChain;
        this.leftEye=eye(layout.leftX(),layout.y(),layout.z());
        this.rightEye=eye(layout.rightX(),layout.y(),layout.z());
    }

    private static ModelPart eye(float x,float y,float z){
        MeshDefinition mesh=new MeshDefinition();
        mesh.getRoot().addOrReplaceChild("eye",
            CubeListBuilder.create().texOffs(0,0).addBox(0,0,0,1,1,1),
            PartPose.offset(x,y,z));
        return LayerDefinition.create(mesh,128,128).bakeRoot().getChild("eye");
    }

    @Override public void render(PoseStack pose,MultiBufferSource buffers,int light,T entity,
                                 float limbSwing,float limbSwingAmount,float partialTick,float ageInTicks,
                                 float netHeadYaw,float headPitch){
        List<ModelPart> chain=headChain.apply(getParentModel());
        if(chain==null||chain.isEmpty())return;
        pose.pushPose();
        try {
            applyBabyTransform(pose,getParentModel());
            for(ModelPart part:chain)part.translateAndRotate(pose);
            VertexConsumer consumer=buffers.getBuffer(RenderType.entityCutoutNoCull(EYES));
            leftEye.render(pose,consumer,light,OverlayTexture.NO_OVERLAY);
            rightEye.render(pose,consumer,light,OverlayTexture.NO_OVERLAY);
        } finally {
            pose.popPose();
        }
    }

    private static void applyBabyTransform(PoseStack pose,EntityModel<?> model){
        if(model instanceof AgeableListModel<?> ageable&&ageable.young){
            if(ageable.scaleHead){
                pose.scale(ageable.babyHeadScale,ageable.babyHeadScale,ageable.babyHeadScale);
                pose.translate(0,ageable.babyYHeadOffset/16f,ageable.babyZHeadOffset/16f);
            }else{
                pose.scale(ageable.babyBodyScale,ageable.babyBodyScale,ageable.babyBodyScale);
                pose.translate(0,ageable.bodyYOffset/16f,0);
            }
        }else if(model instanceof AgeableHierarchicalModel<?> ageable&&ageable.young){
            pose.scale(ageable.youngScaleFactor,ageable.youngScaleFactor,ageable.youngScaleFactor);
            pose.translate(0,ageable.bodyYOffset/16f,0);
        }
    }
}
