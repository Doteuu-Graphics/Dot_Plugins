package com.doteuu.maintenance.logic;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Looks at the clock and the windows, and says what happens. */
public final class Watch {
    private List<Window> windows = List.of();
    private List<Integer> warnings = List.of();
    private Window active;
    private Window next;
    private Instant last;
    /** Windows that have been the next one, with the start they had then. */
    private final Map<String, Instant> known = new HashMap<>();
    private final Map<String, Window> announced = new HashMap<>();

    public void use(List<Window> windows, List<Integer> warnings) {
        this.windows = windows;
        this.warnings = warnings;
        known.keySet().removeIf(id -> windows.stream().noneMatch(w -> w.id().equals(id)));
    }

    public Window active() {
        return active;
    }

    public Window next() {
        return next;
    }

    public List<Event> tick(Instant now) {
        List<Event> events = new ArrayList<>();
        Window before = active;
        active = null;
        next = null;
        for (Window w : windows) {
            if (w.covers(now)) {
                if (active == null || w.endsLaterThan(active)) {
                    active = w;
                }
            } else if (w.start().isAfter(now) && (next == null || w.start().isBefore(next.start())
                || w.start().equals(next.start()) && w.endsLaterThan(next))) {
                next = w;
            }
        }
        if (before == null && active != null) {
            events.add(new Event.Began(active));
        } else if (before != null && active == null) {
            events.add(new Event.Ended(before));
        }
        for (Window w : List.copyOf(announced.values())) {
            Window still = windows.stream().filter(o -> o.id().equals(w.id())).findAny().orElse(null);
            if (still == null || !still.start().isAfter(now)) {
                announced.remove(w.id());
                if (still == null && active == null && before == null) {
                    events.add(new Event.CalledOff(w));
                }
            }
        }
        // one that starts while another is still going on is no news to anybody
        if (active == null && next != null) {
            int left = secondsTo(next, now);
            boolean learnt = !next.start().equals(known.put(next.id(), next.start()));
            int warning = learnt ? late(left) : passed(left);
            if (warning > 0) {
                announced.put(next.id(), next);
                events.add(new Event.Warning(next, warning));
            }
        }
        last = now;
        return events;
    }

    /** For a window just heard of, or moved: what is left, if the first warning is already behind or people expect another time. */
    private int late(int left) {
        return announced.containsKey(next.id()) || !warnings.isEmpty() && left <= warnings.get(0) ? left : 0;
    }

    /** The warning whose moment came since the last look; the latest of them if the server stood still for a while. */
    private int passed(int left) {
        int before = last == null ? left : secondsTo(next, last);
        int found = 0;
        for (int w : warnings) {
            if (w >= left && w < before) {
                found = w;
            }
        }
        return found;
    }

    static int secondsTo(Window w, Instant now) {
        long ms = Duration.between(now, w.start()).toMillis();
        return (int) Math.min(Integer.MAX_VALUE, (ms + 999) / 1000);
    }
}
