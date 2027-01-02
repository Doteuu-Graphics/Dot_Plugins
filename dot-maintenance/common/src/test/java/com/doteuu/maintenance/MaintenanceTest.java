package com.doteuu.maintenance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.doteuu.maintenance.logic.Event;
import com.doteuu.maintenance.logic.Kind;
import com.doteuu.maintenance.logic.Maintenance;
import com.doteuu.maintenance.logic.Plan;
import com.doteuu.maintenance.logic.Texts;
import com.doteuu.maintenance.logic.Window;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;

class MaintenanceTest {
    /** The example of the specification. */
    private static final String EXAMPLE = """
        { "schemaVersion": 1, "future": {"x": 1},
          "windows": [ { "id": "daily-20270102", "kind": "scheduled", "startsAt": "2027-01-02T05:00:00Z",
                         "endsAt": "2027-01-02T05:30:00Z", "message": "매일 하는 정기 점검입니다." } ],
          "allow": { "ops": true, "names": ["Builder"] },
          "warnSeconds": [60, 3600, 10], "safePlaceSeconds": 120 }""";
    private static final Instant T = Instant.parse("2027-01-02T05:00:00Z");
    private final Texts texts = new Texts(ZoneId.of("Asia/Seoul"));
    @TempDir
    Path folder;
    private Maintenance maintenance;
    private int writes;

    @BeforeEach
    void start() {
        maintenance = new Maintenance(folder.resolve("dot"), folder.resolve("own/commands.json"), "0.1.0", LoggerFactory.getLogger("test"));
    }

    private void write(String json) throws Exception {
        Path file = folder.resolve("dot/maintenance.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, json);
        Files.setLastModifiedTime(file, FileTime.fromMillis(1_000_000L + 1000L * ++writes)); // never the same as before
    }

    private JsonObject state() throws Exception {
        return JsonParser.parseString(Files.readString(folder.resolve("dot/maintenance-state.json"))).getAsJsonObject();
    }

    @Test
    void readsTheExample() throws Exception {
        Plan plan = Plan.parse(EXAMPLE);
        assertEquals(List.of(new Window("daily-20270102", Kind.SCHEDULED, T, T.plusSeconds(1800), "매일 하는 정기 점검입니다.")), plan.windows());
        assertEquals(List.of(3600, 60, 10), plan.warnings());
        assertEquals(120, plan.safePlace());
    }

    @Test
    void fillsInWhatIsLeftOut() throws Exception {
        Plan plan = Plan.parse("""
            {"schemaVersion":1,"windows":[{"id":"x","kind":"odd","startsAt":"2027-01-02T05:00:00Z","endsAt":null,"message":"§c빨강\\u0007\\n둘째"}]}""");
        assertEquals(new Window("x", Kind.SCHEDULED, T, null, "c빨강\n둘째"), plan.windows().get(0));
        assertTrue(plan.ops());
        assertEquals(Plan.EMPTY.warnings(), plan.warnings());
        assertEquals(300, plan.safePlace());
    }

    @Test
    void turnsDownWhatMakesNoSense() {
        for (String bad : List.of("", "[]", "{", "{}", "{\"schemaVersion\":2}", "{\"schemaVersion\":1,\"windows\":[{\"id\":\"a b\"}]}",
            "{\"schemaVersion\":1,\"windows\":[{\"id\":\"a\"}]}", "{\"schemaVersion\":1,\"windows\":[{\"id\":\"a\",\"startsAt\":\"soon\"}]}",
            "{\"schemaVersion\":1,\"windows\":[{\"id\":\"a\",\"startsAt\":\"2027-01-02T05:00:00Z\",\"endsAt\":\"2027-01-02T04:00:00Z\"}]}",
            "{\"schemaVersion\":1,\"windows\":7}")) {
            assertThrows(Plan.Unreadable.class, () -> Plan.parse(bad), bad);
        }
    }

    @Test
    void aBrokenFileKeepsTheLastGoodPlanAndSaysWhy() throws Exception {
        write(EXAMPLE);
        maintenance.tick(T.plusSeconds(10));
        assertEquals("daily-20270102", state().get("active").getAsString());
        assertTrue(state().get("error").isJsonNull());
        write("{ broken");
        assertEquals(List.of(), maintenance.tick(T.plusSeconds(12)));
        assertNotNull(maintenance.active());
        assertFalse(state().get("error").isJsonNull());
        write(EXAMPLE);
        maintenance.tick(T.plusSeconds(14));
        assertTrue(state().get("error").isJsonNull());
    }

    @Test
    void aFileThatIsGoneEndsIt() throws Exception {
        write(EXAMPLE);
        maintenance.tick(T.plusSeconds(10));
        Files.delete(folder.resolve("dot/maintenance.json"));
        assertEquals(List.of(), maintenance.tick(T.plusSeconds(12)), "it may just be being replaced");
        assertEquals(1, maintenance.tick(T.plusSeconds(14)).size());
        assertNull(maintenance.active());
        assertTrue(state().get("active").isJsonNull());
    }

    @Test
    void whoMayStay() throws Exception {
        write(EXAMPLE);
        maintenance.tick(T.minusSeconds(10));
        assertTrue(maintenance.mayStay("Steve", false));
        maintenance.tick(T);
        assertFalse(maintenance.mayStay("Steve", false));
        assertTrue(maintenance.mayStay("Steve", true));
        assertTrue(maintenance.mayStay("BUILDER", false));
        write(EXAMPLE.replace("\"ops\": true", "\"ops\": false"));
        maintenance.tick(T.plusSeconds(5));
        assertFalse(maintenance.mayStay("Steve", true));
    }

    @Test
    void tellsTheServerList() throws Exception {
        write(EXAMPLE);
        JsonObject answer = JsonParser.parseString("{\"description\":\"hello\",\"players\":{}}").getAsJsonObject();
        maintenance.tick(T.minusSeconds(90000));
        assertFalse(maintenance.describe(answer, T.minusSeconds(90000), texts), "more than a day away");
        maintenance.tick(T.minusSeconds(80000));
        assertTrue(maintenance.describe(answer, T.minusSeconds(80000), texts));
        assertEquals("upcoming", answer.getAsJsonObject("dotMaintenance").get("state").getAsString());
        assertEquals("hello", answer.get("description").getAsString());
        maintenance.tick(T.plusSeconds(60));
        maintenance.describe(answer, T.plusSeconds(60).plusMillis(123), texts);
        assertEquals(JsonParser.parseString("""
            {"schemaVersion":1,"state":"active","kind":"scheduled","now":"2027-01-02T05:01:00Z","startsAt":"2027-01-02T05:00:00Z",
             "endsAt":"2027-01-02T05:30:00Z","message":"매일 하는 정기 점검입니다."}"""), answer.get("dotMaintenance"));
        assertEquals("정기 점검 중입니다 · 14:30까지\n매일 하는 정기 점검입니다.", answer.getAsJsonObject("description").get("text").getAsString());
    }

    @Test
    void commandsWorkWithoutAFileAndSurviveARestart() throws Exception {
        Window ordered = maintenance.order(T, T, "월드를 고칩니다");
        assertTrue(maintenance.tick(T).get(0) instanceof Event.Began);
        start();
        maintenance.tick(T.plusSeconds(5));
        assertEquals(ordered, maintenance.active());
        assertEquals(ordered, maintenance.end(T.plusSeconds(6)));
        assertTrue(maintenance.tick(T.plusSeconds(7)).get(0) instanceof Event.Ended);
        start();
        assertEquals(List.of(), maintenance.tick(T.plusSeconds(9)));
        assertFalse(Files.exists(folder.resolve("dot/maintenance.json")));
    }

    @Test
    void anOrderForLaterIsReplacedOrTakenBack() {
        maintenance.order(T, T.plusSeconds(600), "");
        maintenance.order(T.plusSeconds(1), T.plusSeconds(1200), "");
        maintenance.tick(T.plusSeconds(2));
        assertEquals(T.plusSeconds(1200), maintenance.next().start());
        assertNotNull(maintenance.end(T.plusSeconds(3)));
        assertTrue(maintenance.tick(T.plusSeconds(4)).get(0) instanceof Event.CalledOff);
        assertNull(maintenance.end(T.plusSeconds(5)));
    }

    @Test
    void aPlannedOneEndedByCommandStaysEndedUntilItIsMoved() throws Exception {
        write(EXAMPLE);
        maintenance.tick(T);
        assertNotNull(maintenance.end(T.plusSeconds(1)));
        maintenance.tick(T.plusSeconds(2));
        assertNull(maintenance.active());
        start();
        maintenance.tick(T.plusSeconds(3));
        assertNull(maintenance.active(), "also after a restart");
        write(EXAMPLE.replace("T05:00:00Z", "T05:00:30Z"));
        maintenance.tick(T.plusSeconds(40));
        assertNotNull(maintenance.active());
    }

    @Test
    void words() {
        Window w = new Window("a", Kind.EMERGENCY, T, T.plusSeconds(1800), "월드를 고치고 있습니다.");
        Event.Warning five = new Event.Warning(w, 300);
        assertEquals("긴급 점검 5분 전", texts.title(five));
        assertEquals("안전한 곳에 머물러 주십시오", texts.subtitle(five, 300));
        assertEquals("5분 뒤(14:00)에 긴급 점검을 시작합니다. 14:30에 끝날 예정입니다. 안전한 곳에 머물러 주십시오.\n월드를 고치고 있습니다.",
            texts.chat(five, T.minusSeconds(300), 300));
        Event.Warning hour = new Event.Warning(w, 3600);
        assertEquals("긴급 점검 1시간 전", texts.title(hour));
        assertEquals("월드를 고치고 있습니다.", texts.subtitle(hour, 300));
        assertEquals("긴급 점검 13분 전", texts.title(new Event.Warning(w, 754)));
        assertEquals("긴급 점검 1분 30초 전", texts.title(new Event.Warning(w, 90)));
        assertEquals("7", texts.title(new Event.Warning(w, 7)));
        assertEquals("긴급 점검 · 안전한 곳에 머물러 주십시오", texts.subtitle(new Event.Warning(w, 7), 300));
        assertEquals("14:30에 끝날 예정입니다. (약 30분 뒤)", texts.end(w, T));
        assertEquals("1월 2일 14:30에 끝날 예정입니다. (약 24시간 뒤)", texts.end(w, T.minusSeconds(84600)));
        assertEquals("긴급 점검 중입니다", texts.motd(new Window("a", Kind.EMERGENCY, T, null, ""), T));
    }
}
