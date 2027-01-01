package com.doteuu.maintenance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.doteuu.maintenance.logic.Event;
import com.doteuu.maintenance.logic.Kind;
import com.doteuu.maintenance.logic.Plan;
import com.doteuu.maintenance.logic.Watch;
import com.doteuu.maintenance.logic.Window;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class WatchTest {
    private static final Instant T = Instant.parse("2027-01-02T05:00:00Z");
    private final Watch watch = new Watch();

    private static Window window(String id, int start, Integer end) {
        return new Window(id, Kind.SCHEDULED, T.plusSeconds(start), end == null ? null : T.plusSeconds(end), "");
    }

    private void use(Window... windows) {
        watch.use(List.of(windows), Plan.EMPTY.warnings());
    }

    /** Twenty looks a second from one second to another, as short words. */
    private List<String> run(int from, int to) {
        List<String> seen = new ArrayList<>();
        for (int i = from * 20; i <= to * 20; i++) {
            look(T.plusMillis(i * 50L + 7)).forEach(seen::add);
        }
        return seen;
    }

    private Stream<String> look(Instant now) {
        return watch.tick(now).stream().map(e -> e.getClass().getSimpleName() + " " + e.window().id()
            + (e instanceof Event.Warning w ? " " + w.seconds() : ""));
    }

    @Test
    void everyWarningComesOnceThenItBeginsAndEnds() {
        use(window("a", 0, 60));
        List<String> expected = new ArrayList<>();
        Plan.EMPTY.warnings().forEach(s -> expected.add("Warning a " + s));
        expected.add("Began a");
        expected.add("Ended a");
        assertEquals(expected, run(-4000, 90));
    }

    @Test
    void heardOfLateSaysWhatIsLeftAtOnce() {
        use(window("a", 0, 60));
        assertEquals(List.of("Warning a 754", "Warning a 600"), run(-754, -500));
    }

    @Test
    void farAwayIsNotAnnounced() {
        use(window("a", 0, 60));
        assertEquals(List.of(), run(-5000, -3700));
    }

    @Test
    void afterAPauseOnlyTheLatestWarningIsGiven() {
        use(window("a", 0, 60));
        run(-4000, -3900);
        assertEquals(List.of("Warning a 300"), look(T.minusSeconds(290)).toList());
        assertEquals(List.of("Warning a 7"), look(T.minusMillis(6400)).toList());
    }

    @Test
    void alreadyGoingOnWhenTheServerStarts() {
        use(window("a", -100, null));
        assertEquals(List.of("Began a"), run(0, 100));
        use();
        assertEquals(List.of("Ended a"), run(101, 110));
    }

    @Test
    void theOneThatEndsLastIsShownAndNoEndIsLast() {
        use(window("a", 0, 50), window("b", 0, 90), window("c", 0, 70));
        run(0, 1);
        assertEquals("b", watch.active().id());
        use(window("a", 0, 50), window("b", 0, 90), window("c", 0, null));
        assertEquals(List.of(), run(1, 2));
        assertEquals("c", watch.active().id());
    }

    @Test
    void oneThatStartsDuringAnotherIsNotAnnounced() {
        use(window("a", 0, 100), window("b", 50, 200));
        assertEquals(List.of("Began a"), run(0, 199));
        assertEquals(List.of("Ended b"), run(200, 210));
    }

    @Test
    void theNextOneIsAnnouncedWhenTheFirstIsOver() {
        use(window("a", 0, 100), window("b", 400, 500));
        assertEquals(List.of("Began a", "Ended a", "Warning b 300"), run(0, 150));
        assertEquals("b", watch.next().id());
    }

    @Test
    void movedAndCalledOffAreTold() {
        use(window("a", 0, 60));
        assertEquals(List.of("Warning a 60"), run(-60, -50));
        use(window("a", 9000, 9100));
        assertEquals(List.of("Warning a 9050"), run(-50, -45));
        use();
        assertEquals(List.of("CalledOff a"), run(-44, -40));
        assertNull(watch.next());
    }

    @Test
    void oneNobodyHeardOfGoesQuietly() {
        use(window("a", 9000, 9100));
        run(0, 10);
        use();
        assertEquals(List.of(), run(11, 20));
    }
}
