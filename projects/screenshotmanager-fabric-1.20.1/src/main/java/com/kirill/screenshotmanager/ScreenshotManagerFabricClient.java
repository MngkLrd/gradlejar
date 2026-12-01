package com.kirill.screenshotmanager;

import com.kirill.screenshotmanager.client.StudioClient;
import net.fabricmc.api.ClientModInitializer;

public final class ScreenshotManagerFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        StudioClient.initFabric();
    }
}
