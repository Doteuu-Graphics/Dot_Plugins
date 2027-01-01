package com.doteuu.dotchat.mc.client;

import com.google.common.collect.MapMaker;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;

/**
 * Where a line came from. Minecraft builds the finished line early and may show it later, so what is known is kept
 * next to the line itself (compared by identity) until it reaches the chat.
 */
public record Origin(String chatType, String senderName, UUID sender) {
    private static final Map<Component, Origin> KNOWN = new MapMaker().weakKeys().makeMap();

    public static void decorated(Component line, ChatType.Bound bound) {
        String type = bound.chatType().unwrapKey().map(key -> key.location().toString()).orElse("unknown:unknown");
        KNOWN.put(line, new Origin(type, bound.name().getString(), null));
    }

    public static void signed(Component line, UUID sender) {
        KNOWN.computeIfPresent(line, (l, known) -> new Origin(known.chatType, known.senderName, sender));
    }

    static Origin of(Component line) {
        return KNOWN.get(line);
    }
}
