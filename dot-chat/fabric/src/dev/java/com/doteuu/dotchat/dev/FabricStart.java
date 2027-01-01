package com.doteuu.dotchat.dev;

import com.doteuu.dotchat.mc.RawPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class FabricStart implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        if ("host".equals(System.getProperty("dotchat.role"))) {
            // like a server without Dot Chat: only the proxy may answer the guest
            ServerPlayNetworking.unregisterGlobalReceiver(RawPayload.TYPE.id());
        }
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> TestRun.start());
    }
}
