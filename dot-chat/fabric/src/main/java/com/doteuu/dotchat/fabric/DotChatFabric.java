package com.doteuu.dotchat.fabric;

import com.doteuu.dotchat.mc.DotChat;
import com.doteuu.dotchat.mc.RawPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class DotChatFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        DotChat.init(new FabricPlatform());
        PayloadTypeRegistry.playC2S().register(RawPayload.TYPE, RawPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(RawPayload.TYPE, RawPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(RawPayload.TYPE,
            (payload, context) -> DotChat.received(context.player(), payload));
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register((message, sender, type) -> {
            DotChat.chat(sender, message.signedContent());
            return true;
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> DotChat.left(handler.player));
    }
}
