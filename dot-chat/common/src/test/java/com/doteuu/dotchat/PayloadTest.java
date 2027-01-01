package com.doteuu.dotchat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.doteuu.dotchat.logic.CommandHint;
import com.doteuu.dotchat.logic.Fingerprint;
import com.doteuu.dotchat.logic.HintQueue;
import com.doteuu.dotchat.logic.Kind;
import com.doteuu.dotchat.net.HintRelay;
import com.doteuu.dotchat.net.Payload;
import com.doteuu.dotchat.net.Payload.Hello;
import com.doteuu.dotchat.net.Payload.Hint;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PayloadTest {
    private static final UUID A = new UUID(1, 1);
    private static final UUID B = new UUID(2, 2);
    private static final UUID C = new UUID(3, 3);

    @Test
    void comesBackTheSame() {
        for (Kind kind : Kind.values()) {
            for (UUID sender : new UUID[] {A, null}) {
                Hint hint = new Hint(kind, sender, Fingerprint.of("안녕 hello"));
                assertEquals(Optional.of(hint), Payload.decode(hint.encode()));
            }
        }
        assertEquals(Optional.of(new Hello()), Payload.decode(new Hello().encode()));
    }

    /** These bytes are what other programs speak; if this test has to change, VERSION has to go up. */
    @Test
    void theBytesStayAsTheyAre() {
        assertEquals("0100", HexFormat.of().formatHex(new Hello().encode()));
        Hint hint = new Hint(Kind.WHISPER, new UUID(0x0102030405060708L, 0x090a0b0c0d0e0f10L), Fingerprint.of("hi"));
        assertEquals("01010101" + "0102030405060708090a0b0c0d0e0f10" + "0002" + "8f434346648f6b96",
            HexFormat.of().formatHex(hint.encode()));
        assertEquals("01010200" + "0002" + "8f434346648f6b96",
            HexFormat.of().formatHex(new Hint(Kind.NOTICE, null, Fingerprint.of("hi")).encode()));
    }

    @Test
    void skipsWhatItDoesNotKnow() {
        byte[] good = new Hint(Kind.PUBLIC, A, Fingerprint.of("hi")).encode();
        assertTrue(Payload.decode(Arrays.copyOf(good, good.length + 9)).isPresent(), "fields added later");
        for (int i = 0; i < good.length; i++) {
            assertTrue(Payload.decode(Arrays.copyOf(good, i)).isEmpty(), "cut off at " + i);
        }
        byte[] newer = good.clone();
        newer[0] = 2;
        assertTrue(Payload.decode(newer).isEmpty());
        assertTrue(Payload.decode(new byte[] {1, 9}).isEmpty());
        assertTrue(Payload.decode(new byte[] {1, 1, 77, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}).isEmpty());
    }

    @Test
    void findsTheWordsInTheLine() {
        assertTrue(Fingerprint.of("안녕").isIn("[VIP] Steve: §a안녕"));
        assertTrue(Fingerprint.of("  hello   world ").isIn("Steve » hello world [12:30]"));
        assertFalse(Fingerprint.of("hi").isIn("hi Steve, welcome"), "short words only count at the end");
        assertFalse(Fingerprint.of("hello").isIn("hell"));
        assertFalse(Fingerprint.of("").isIn("anything"));
    }

    @Test
    void hintsWaitInOrderAndRunOut() {
        HintQueue queue = new HintQueue();
        Hint first = new Hint(Kind.WHISPER, A, Fingerprint.of("hello"));
        Hint second = new Hint(Kind.PUBLIC, B, Fingerprint.of("hello"));
        queue.add(first, 0);
        queue.add(first, 10); // the proxy and the server both said so
        queue.add(second, 20);
        assertNull(queue.take("something else", 30));
        assertEquals(first, queue.take("A: hello", 30));
        assertEquals(second, queue.take("B: hello", 30));
        assertNull(queue.take("A: hello", 30));
        queue.add(first, 100);
        assertNull(queue.take("A: hello", 5000));
    }

    @Test
    void readsCommands() {
        assertEquals(Optional.of(new CommandHint(Kind.WHISPER, "Steve", "hi there")), CommandHint.parse("/msg Steve hi there"));
        assertEquals(Optional.of(new CommandHint(Kind.WHISPER, "Steve", "안녕")), CommandHint.parse("귓 Steve 안녕"));
        assertEquals(Optional.of(new CommandHint(Kind.WHISPER, "Steve", "hi")), CommandHint.parse("essentials:TELL  Steve  hi"));
        assertEquals(Optional.of(new CommandHint(Kind.WHISPER, null, "hi")), CommandHint.parse("/r hi"));
        assertEquals(Optional.of(new CommandHint(Kind.NOTICE, null, "점검")), CommandHint.parse("공지 점검"));
        for (String other : new String[] {"", "/", "/msg", "/msg Steve", "/home base", "/r"}) {
            assertEquals(Optional.empty(), CommandHint.parse(other), other);
        }
    }

    private record Sent(UUID to, Payload what) {
    }

    @Test
    void theRelayOnlyTalksToPlayersWithTheMod() {
        List<Sent> sent = new ArrayList<>();
        HintRelay relay = new HintRelay((to, bytes) -> sent.add(new Sent(to, Payload.decode(bytes).orElseThrow())));
        List<UUID> everyone = List.of(A, B, C);

        relay.chat(A, "hello", everyone);
        assertTrue(sent.isEmpty());

        relay.received(A, new Hello().encode());
        relay.received(B, new Hello().encode());
        relay.received(C, new byte[] {5, 5});
        assertEquals(List.of(new Sent(A, new Hello()), new Sent(B, new Hello())), sent);

        sent.clear();
        relay.chat(C, "hello", everyone);
        Hint hint = new Hint(Kind.PUBLIC, C, Fingerprint.of("hello"));
        assertEquals(List.of(new Sent(A, hint), new Sent(B, hint)), sent);

        relay.left(B);
        sent.clear();
        relay.chat(C, "hello", everyone);
        assertEquals(1, sent.size());
    }

    @Test
    void whispersAreOnlyMentionedToTheTwo() {
        List<Sent> sent = new ArrayList<>();
        HintRelay relay = new HintRelay((to, bytes) -> sent.add(new Sent(to, Payload.decode(bytes).orElseThrow())));
        List<UUID> everyone = List.of(A, B, C);
        everyone.forEach(p -> relay.received(p, new Hello().encode()));

        sent.clear();
        relay.command(A, "/msg Bob psst", name -> name.equals("Bob") ? B : null, everyone);
        assertEquals(List.of(A, B), sent.stream().map(Sent::to).toList());
        assertNotNull(sent.get(0).what());

        sent.clear();
        relay.command(B, "/r what", name -> null, everyone);
        assertEquals(List.of(B, A), sent.stream().map(Sent::to).toList());

        sent.clear();
        relay.command(C, "/r nobody", name -> null, everyone);
        relay.command(C, "/msg Nobody hi", name -> null, everyone);
        assertEquals(List.of(C, C), sent.stream().map(Sent::to).toList());

        sent.clear();
        relay.command(C, "/say hi all", name -> null, everyone);
        assertEquals(everyone, sent.stream().map(Sent::to).toList());
        assertArrayEquals(new Hint(Kind.NOTICE, C, Fingerprint.of("hi all")).encode(), sent.get(0).what().encode());
    }
}
