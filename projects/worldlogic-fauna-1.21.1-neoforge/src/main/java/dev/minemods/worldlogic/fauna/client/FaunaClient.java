package dev.minemods.worldlogic.fauna.client;
import dev.minemods.worldlogic.fauna.FaunaMod;
import dev.minemods.worldlogic.api.client.WorldLogicAnimationClient;
import dev.minemods.worldlogic.fauna.api.FaunaSpecies;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
@Mod(value=FaunaSpecies.NAMESPACE,dist=Dist.CLIENT)
public final class FaunaClient {
    public FaunaClient(IEventBus bus){
        bus.addListener(FaunaVanillaEyes::addLayers);
        bus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e)->{
            for(var p:FaunaSpecies.all()) e.registerLayerDefinition(FaunaModel.layer(p),()->FaunaModel.createLayer(p));
        });
        bus.addListener((EntityRenderersEvent.RegisterRenderers e)->{
            FaunaMod.types().forEach((p,t)->{
                e.registerEntityRenderer(t.get(),ctx->new FaunaRenderer(ctx,p));
                WorldLogicAnimationClient.registerRig(t.get(),model->
                    model instanceof FaunaModel fauna?fauna.animationRig():java.util.Map.of());
            });
        });
    }
}
