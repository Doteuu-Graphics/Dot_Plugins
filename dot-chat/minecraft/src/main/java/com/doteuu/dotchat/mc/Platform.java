package com.doteuu.dotchat.mc;

import java.nio.file.Path;
import net.minecraft.server.level.ServerPlayer;

/** The few things Fabric and NeoForge do differently. */
public interface Platform {
    boolean isModLoaded(String id);

    Path configDir();

    /** Does nothing when the player's game does not know the channel. */
    void sendToPlayer(ServerPlayer player, RawPayload payload);

    boolean canSendToServer();

    void sendToServer(RawPayload payload);
}
