package com.doteuu.dotchat.mc;

import com.doteuu.dotchat.net.HintRelay;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The server half of the mod. It also runs inside a single-player game. */
public final class DotChat {
    public static final String ID = "dot_chat";
    public static final Logger LOG = LoggerFactory.getLogger("Dot Chat");

    private static Platform platform;
    private static MinecraftServer server;
    private static final HintRelay RELAY = new HintRelay(DotChat::send);

    private DotChat() {
    }

    public static void init(Platform platform) {
        DotChat.platform = platform;
    }

    public static Platform platform() {
        return platform;
    }

    public static void received(ServerPlayer from, RawPayload payload) {
        server = from.server;
        RELAY.received(from.getUUID(), payload.bytes());
    }

    public static void chat(ServerPlayer sender, String text) {
        RELAY.chat(sender.getUUID(), text, everyone(sender.server));
    }

    public static void command(ServerPlayer sender, String line) {
        RELAY.command(sender.getUUID(), line, name -> {
            ServerPlayer target = sender.server.getPlayerList().getPlayerByName(name);
            return target == null ? null : target.getUUID();
        }, everyone(sender.server));
    }

    public static void left(ServerPlayer player) {
        RELAY.left(player.getUUID());
    }

    private static Collection<UUID> everyone(MinecraftServer server) {
        List<ServerPlayer> players = server.getPlayerList().getPlayers();
        return players.stream().map(ServerPlayer::getUUID).toList();
    }

    private static void send(UUID to, byte[] bytes) {
        ServerPlayer player = server.getPlayerList().getPlayer(to);
        if (player != null) {
            platform.sendToPlayer(player, new RawPayload(bytes));
        }
    }
}
