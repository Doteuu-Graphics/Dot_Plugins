package com.doteuu.dotchat.neoforge;

import com.doteuu.dotchat.mc.DotChat;
import com.doteuu.dotchat.mc.RawPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(DotChat.ID)
public final class DotChatNeoForge {
    public DotChatNeoForge(IEventBus modBus) {
        DotChat.init(new NeoForgePlatform());
        modBus.addListener(DotChatNeoForge::registerPayloads);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (ServerChatEvent event) ->
            DotChat.chat(event.getPlayer(), event.getRawText()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                DotChat.left(player);
            }
        });
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        // optional: players and servers without Dot Chat can still connect
        event.registrar("1").optional().playBidirectional(RawPayload.TYPE, RawPayload.CODEC, (payload, context) -> {
            if (context.flow().isServerbound()) {
                DotChat.received((ServerPlayer) context.player(), payload);
            } else {
                DotChatNeoForgeClient.received(payload);
            }
        });
    }
}
