package com.doteuu.dotchat.fabric;

import com.doteuu.dotchat.mc.Platform;
import com.doteuu.dotchat.mc.RawPayload;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

final class FabricPlatform implements Platform {
    @Override
    public boolean isModLoaded(String id) {
        return FabricLoader.getInstance().isModLoaded(id);
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public void sendToPlayer(ServerPlayer player, RawPayload payload) {
        if (ServerPlayNetworking.canSend(player, RawPayload.TYPE)) {
            ServerPlayNetworking.send(player, payload);
        }
    }

    @Override
    public boolean canSendToServer() {
        return ClientPlayNetworking.canSend(RawPayload.TYPE);
    }

    @Override
    public void sendToServer(RawPayload payload) {
        ClientPlayNetworking.send(payload);
    }
}
