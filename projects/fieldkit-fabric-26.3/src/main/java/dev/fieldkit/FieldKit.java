package dev.fieldkit;

import dev.fieldkit.client.ClientRegistration;
import net.fabricmc.api.ClientModInitializer;

/** Fabric client entrypoint. */
public final class FieldKit implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientRegistration.register();
    }
}
