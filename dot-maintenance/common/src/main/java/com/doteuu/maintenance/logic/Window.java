package com.doteuu.maintenance.logic;

import java.time.Instant;

/** One maintenance. {@code end} is null while nobody knows when it will be over; {@code message} may be empty. */
public record Window(String id, Kind kind, Instant start, Instant end, String message) {
    boolean covers(Instant now) {
        return !start.isAfter(now) && (end == null || end.isAfter(now));
    }

    boolean endsLaterThan(Window other) {
        return end == null || other.end != null && end.isAfter(other.end);
    }
}
