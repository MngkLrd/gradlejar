package dev.minemods.culinary.client;
import dev.minemods.culinary.registry.ModBlockEntities;
import dev.minemods.culinary.registry.ModMenus;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
public final class ClientBootstrap {
    public static void register(IEventBus modBus) {
        modBus.addListener(ClientBootstrap::registerScreens);
        modBus.addListener(ClientBootstrap::registerRenderers);
    }
    private static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.COOKING_POT.get(), CookingPotScreen::new);
    }
    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.CUTTING_BOARD.get(), CuttingBoardRenderer::new);
    }
    private ClientBootstrap() {}
}
