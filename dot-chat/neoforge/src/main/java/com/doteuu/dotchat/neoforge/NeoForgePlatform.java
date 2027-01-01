package com.doteuu.dotchat.neoforge;

import com.doteuu.dotchat.mc.Platform;
import com.doteuu.dotchat.mc.RawPayload;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;

final class NeoForgePlatform implements Platform {
    @Override
    public boolean isModLoaded(String id) {
        return ModList.get().isLoaded(id);
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public void sendToPlayer(ServerPlayer player, RawPayload payload) {
        if (player.connection.hasChannel(RawPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    @Override
    public boolean canSendToServer() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        return connection != null && connection.hasChannel(RawPayload.TYPE);
    }

    @Override
    public void sendToServer(RawPayload payload) {
        PacketDistributor.sendToServer(payload);
    }
}
