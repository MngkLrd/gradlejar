package dev.minemods.worldlogic.fauna.client;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import dev.minemods.worldlogic.fauna.entity.WildSpeciesEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
public final class FaunaRenderer extends MobRenderer<WildSpeciesEntity,FaunaModel> {
    private final ResourceLocation texture;
    public FaunaRenderer(EntityRendererProvider.Context context,FaunaSpecies.Profile p){
        super(context,new FaunaModel(context.bakeLayer(FaunaModel.layer(p)),p),p.width()*.4f);
        texture=ResourceLocation.fromNamespaceAndPath(FaunaSpecies.NAMESPACE,"textures/entity/"+p.path()+".png");
        addLayer(new FaunaEyesLayer(this));
    }
    @Override public ResourceLocation getTextureLocation(WildSpeciesEntity entity){return texture;}
}
