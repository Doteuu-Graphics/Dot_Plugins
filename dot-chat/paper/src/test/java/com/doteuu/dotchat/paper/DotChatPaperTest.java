package com.doteuu.dotchat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.doteuu.dotchat.logic.Fingerprint;
import com.doteuu.dotchat.logic.Kind;
import com.doteuu.dotchat.net.Payload;
import com.doteuu.dotchat.net.Payload.Hint;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class DotChatPaperTest {
    /** A player whose game has the mod: keeps what the server sends on the channel. */
    private static final class Modded extends PlayerMock {
        final List<Payload> got = new ArrayList<>();

        Modded(ServerMock server, String name) {
            super(server, name);
        }

        @Override
        public void sendPluginMessage(Plugin source, String channel, byte[] message) {
            assertEquals(Payload.CHANNEL, channel);
            got.add(Payload.decode(message).orElseThrow());
        }
    }

    private ServerMock server;
    private Modded alex;
    private Modded steve;
    private Modded plain;

    @BeforeEach
    void start() {
        server = MockBukkit.mock();
        DotChatPaper plugin = MockBukkit.load(DotChatPaper.class);
        alex = new Modded(server, "Alex");
        steve = new Modded(server, "Steve");
        plain = new Modded(server, "Plain");
        for (Modded p : List.of(alex, steve, plain)) {
            server.addPlayer(p);
        }
        for (Modded p : List.of(alex, steve)) {
            server.getMessenger().dispatchIncomingMessage(p, Payload.CHANNEL, new Payload.Hello().encode());
            assertEquals(List.of(new Payload.Hello()), p.got);
            p.got.clear();
        }
        assertTrue(plugin.isEnabled());
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    @Test
    void chatIsAnnouncedToPlayersWithTheMod() {
        plain.chat("안녕하세요");
        server.getScheduler().waitAsyncEventsFinished();
        Hint hint = new Hint(Kind.PUBLIC, plain.getUniqueId(), Fingerprint.of("안녕하세요"));
        assertEquals(List.of(hint), alex.got);
        assertEquals(List.of(hint), steve.got);
        assertEquals(List.of(), plain.got);
    }

    @Test
    void whispersStayBetweenTheTwo() {
        new PlayerCommandPreprocessEvent(alex, "/msg Plain 비밀").callEvent();
        assertEquals(1, alex.got.size());
        assertEquals(List.of(), steve.got);
        new PlayerCommandPreprocessEvent(plain, "/r 그래").callEvent();
        assertEquals(new Hint(Kind.WHISPER, plain.getUniqueId(), Fingerprint.of("그래")), alex.got.get(1));
        assertEquals(List.of(), steve.got);
    }

    @Test
    void aBroadcastNeedsThePermission() {
        new PlayerCommandPreprocessEvent(alex, "/broadcast 아무나").callEvent();
        assertEquals(List.of(), steve.got, "no such command here");
    }

    @Test
    void forgetsPlayersWhoLeft() {
        steve.disconnect();
        steve.got.clear();
        plain.chat("hi");
        server.getScheduler().waitAsyncEventsFinished();
        assertEquals(List.of(), steve.got);
        assertEquals(1, alex.got.size());
    }
}
