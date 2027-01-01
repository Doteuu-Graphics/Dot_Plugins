package com.doteuu.dotchat.dev.mixin;

import java.util.Map;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPacketListener.class)
public interface PlayerNames {
    @Accessor("playerInfoMap")
    Map<UUID, PlayerInfo> dotchat_dev$all();
}
