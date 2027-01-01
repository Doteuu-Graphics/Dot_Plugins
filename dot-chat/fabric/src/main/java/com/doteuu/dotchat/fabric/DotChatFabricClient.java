package com.doteuu.dotchat.fabric;

import com.doteuu.dotchat.mc.RawPayload;
import com.doteuu.dotchat.mc.client.DotChatClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class DotChatFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        DotChatClient.init();
        ClientPlayNetworking.registerGlobalReceiver(RawPayload.TYPE, (payload, context) -> DotChatClient.received(payload));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> DotChatClient.tick());
    }
}
