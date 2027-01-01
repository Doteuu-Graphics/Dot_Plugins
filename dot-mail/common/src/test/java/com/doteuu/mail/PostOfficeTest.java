package com.doteuu.mail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.doteuu.mail.logic.Catalogue;
import com.doteuu.mail.logic.Mail;
import com.doteuu.mail.logic.PostOffice;
import com.doteuu.mail.logic.Taken;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

class PostOfficeTest {
    private static final Instant T = Instant.parse("2027-01-02T05:00:00Z");
    private static final UUID ALEX = new UUID(1, 1);
    private static final UUID STEVE = new UUID(2, 2);
    private static final Set<String> ITEMS = Set.of("cobblemon:poke_ball", "minecraft:diamond");
    /** The example of the specification. */
    private static final String EXAMPLE = """
        { "schemaVersion": 1, "id": "ID", "action": "send", "from": "운영팀", "title": "새해 선물",
          "body": "모두 새해 복 많이 받으세요!", "to": { "all": true, "names": [] },
          "items": [{ "id": "cobblemon:poke_ball", "count": 16 }],
          "sentAt": "2027-01-02T05:00:00Z", "expiresAt": "2027-02-01T05:00:00Z" }""";
    @TempDir
    Path folder;
    private PostOffice office;

    @BeforeEach
    void restart() throws IOException {
        office = new PostOffice(folder.resolve("dot"), folder.resolve("world/dot-mail/mails.json"), "0.1.0", ITEMS::contains, LoggerFactory.getLogger("test"));
    }

    private Path put(String name, String json) throws IOException {
        Path file = Files.createDirectories(folder.resolve("dot/mail/outbox")).resolve(name + ".json");
        return Files.writeString(file, json.replace("\"ID\"", "\"" + name.replace(".cancel", "") + "\""));
    }

    private static String to(String names) {
        return EXAMPLE.replace("\"all\": true, \"names\": []", "\"all\": false, \"names\": [" + names + "]");
    }

    private List<String> box(UUID player) {
        return office.mailbox(player, T.plusSeconds(60)).stream().map(Mail::id).toList();
    }

    private JsonObject state() throws IOException {
        office.tell(T.plusSeconds(1000));
        return JsonParser.parseString(Files.readString(folder.resolve("dot/mail/state.json"))).getAsJsonObject();
    }

    @Test
    void aLetterToEverybodyIsKeptAndTheFileRemoved() throws IOException {
        Path file = put("a", EXAMPLE);
        Mail mail = new Mail("a", "운영팀", "새해 선물", "모두 새해 복 많이 받으세요!", true, List.of(),
            List.of(new Mail.Attachment("cobblemon:poke_ball", 16)), T, Instant.parse("2027-02-01T05:00:00Z"));
        assertEquals(List.of(mail), office.collect(T));
        assertFalse(Files.exists(file));
        restart();
        assertEquals(List.of(mail), office.mailbox(ALEX, T), "also after a crash right now, and for somebody never seen");
        assertEquals(List.of(), office.mailbox(ALEX, Instant.parse("2027-02-01T05:00:00Z")), "not once it has expired");
    }

    @Test
    void theSameIdIsSentOnce() throws IOException {
        put("a", EXAMPLE);
        office.collect(T);
        restart();
        Path again = put("a", EXAMPLE);
        assertEquals(List.of(), office.collect(T));
        assertFalse(Files.exists(again));
        assertEquals(List.of("a"), box(ALEX));
    }

    @Test
    void namesFindTheirPersonAndStayWithThem() throws IOException {
        office.joined(ALEX, "Alex");
        put("known", to("\"aLEX\""));
        put("unknown", to("\"Steve\""));
        office.collect(T);
        assertEquals(List.of("known"), box(ALEX));
        assertEquals(List.of(), box(STEVE));
        office.joined(STEVE, "STEVE");
        assertEquals(List.of("unknown"), box(STEVE));
        office.saveIfNeeded();
        restart();
        office.joined(new UUID(3, 3), "Steve");
        assertEquals(List.of(), box(new UUID(3, 3)), "the next one with that name gets nothing");
        assertEquals(List.of("unknown"), box(STEVE));
    }

    @Test
    void takenBackEvenWhenBothWaitTogether() throws IOException {
        put("a", EXAMPLE);
        office.collect(T);
        put("a.cancel", "{\"schemaVersion\":1,\"id\":\"ID\",\"action\":\"cancel\"}");
        put("b", EXAMPLE);
        put("b.cancel", "{\"schemaVersion\":1,\"id\":\"ID\",\"action\":\"cancel\"}");
        assertEquals(List.of(), office.collect(T));
        assertEquals(List.of(), box(ALEX));
        assertTrue(state().getAsJsonArray("mails").get(0).getAsJsonObject().get("cancelled").getAsBoolean());
    }

    @Test
    void whatCannotBeSentIsExplained() throws IOException {
        put("item", EXAMPLE.replace("cobblemon:poke_ball", "foo:bar"));
        put("json", "{ broken");
        put("nobody", to(""));
        put("many", EXAMPLE.replace("16", "6401"));
        put("title", EXAMPLE.replace("새해 선물", "가".repeat(61)));
        put("other", EXAMPLE.replace("\"ID\"", "\"name\""));
        Path newer = put("newer", EXAMPLE.replace("\"schemaVersion\": 1", "\"schemaVersion\": 2"));
        Path half = folder.resolve("dot/mail/outbox/half.json.tmp");
        Files.writeString(half, "{");
        assertEquals(List.of(), office.collect(T));
        assertTrue(Files.exists(newer), "for a newer version of this mod");
        assertTrue(Files.exists(half));
        assertEquals(2, Files.list(folder.resolve("dot/mail/outbox")).count());
        var failed = state().getAsJsonArray("failed");
        assertEquals(6, failed.size());
        assertTrue(failed.toString().contains("\"id\":\"item\",\"reason\":\"unknown item: foo:bar\""), failed.toString());
    }

    @Test
    void theStateCountsReadersAndTakers() throws IOException {
        put("a", EXAMPLE);
        Mail mail = office.collect(T).get(0);
        office.count(ALEX, Taken.NOTHING.reading(mail).taking(mail, List.of(10)));
        office.count(STEVE, Taken.NOTHING.taking(mail, List.of(16)));
        JsonObject m = state().getAsJsonArray("mails").get(0).getAsJsonObject();
        assertEquals("1 1", m.get("read") + " " + m.get("claimed"));
        assertFalse(state().toString().contains(ALEX.toString()));
        office.count(STEVE, Taken.NOTHING);
        office.tell(T.plusSeconds(2000));
        m = JsonParser.parseString(Files.readString(folder.resolve("dot/mail/state.json"))).getAsJsonObject().getAsJsonArray("mails").get(0).getAsJsonObject();
        assertEquals("0", m.get("claimed").toString(), "after the player's file went back to an earlier time");
    }

    @Test
    void aLostRecordIsMadeAgain() throws IOException {
        put("a", EXAMPLE);
        put("b", EXAMPLE);
        office.collect(T);
        Mail a = office.mailbox(ALEX, T).stream().filter(m -> m.id().equals("a")).findAny().orElseThrow();
        office.count(ALEX, Taken.NOTHING.reading(a).taking(a, List.of(16)));
        office.saveIfNeeded();
        restart();
        Taken again = office.remembered(ALEX);
        assertTrue(again.empty(a) && again.hasRead(a));
        assertFalse(again.empty(office.mailbox(ALEX, T).stream().filter(m -> m.id().equals("b")).findAny().orElseThrow()), "the other one waits");
        assertEquals(Taken.NOTHING, office.remembered(STEVE));
    }

    @Test
    void theStateIsNotWrittenMoreThanEveryFiveSeconds() throws IOException {
        office.tell(T);
        Path state = folder.resolve("dot/mail/state.json");
        put("a", EXAMPLE);
        office.collect(T);
        String before = Files.readString(state);
        office.tell(T.plusSeconds(4));
        assertEquals(before, Files.readString(state));
        office.tell(T.plusSeconds(5));
        assertTrue(Files.readString(state).contains("새해 선물"));
    }

    @Test
    void onlyOldLettersNobodyCanOpenAreForgotten() throws IOException {
        for (int i = 0; i < 205; i++) {
            put("m%03d".formatted(i), i < 3 ? EXAMPLE.replace("2027-02-01", "2027-01-01") : EXAMPLE);
        }
        office.collect(T);
        assertEquals(200, state().getAsJsonArray("mails").size());
        assertEquals(Set.of("m000", "m001", "m002"), office.gone());
        assertEquals(202, box(ALEX).size());
        put("m000", EXAMPLE);
        assertEquals(List.of(), office.collect(T), "and never sent again");
    }

    @Test
    void aDamagedStoreIsNotWrittenOver() throws IOException {
        Path store = folder.resolve("world/dot-mail/mails.json");
        Files.createDirectories(store.getParent());
        Files.writeString(store, "{ broken");
        assertThrows(IOException.class, this::restart);
        assertEquals("{ broken", Files.readString(store));
    }

    @Test
    void takingInParts() {
        Mail mail = new Mail("a", "", "t", "", true, List.of(), List.of(new Mail.Attachment("x", 100), new Mail.Attachment("y", 1)), T, null);
        Taken taken = Taken.NOTHING.taking(mail, List.of(64, 1));
        assertEquals(List.of(36, 0), taken.left(mail));
        assertFalse(taken.empty(mail));
        taken = taken.taking(mail, List.of(36, 0));
        assertTrue(taken.empty(mail));
        assertEquals(Map.of("a", List.of(100, 1)), taken.items());
        assertEquals(Taken.NOTHING, taken.reading(mail).without(Set.of("a")));
    }

    @Test
    void theCatalogueIsWrittenOnlyWhenItChanges() throws IOException {
        Path dot = folder.resolve("dot");
        List<Catalogue.Entry> items = List.of(new Catalogue.Entry("cobblemon:poke_ball", "몬스터볼", "Poké Ball", "Cobblemon", 64));
        assertTrue(Catalogue.write(dot, "1.21.1", items, T));
        assertFalse(Catalogue.write(dot, "1.21.1", items, T.plusSeconds(60)));
        assertEquals(JsonParser.parseString("""
            {"schemaVersion":1,"at":"2027-01-02T05:00:00Z","game":"1.21.1",
             "items":[{"id":"cobblemon:poke_ball","name":"몬스터볼","nameEn":"Poké Ball","source":"Cobblemon","maxCount":64}]}"""),
            JsonParser.parseString(Files.readString(dot.resolve("items.json"))));
    }
}
