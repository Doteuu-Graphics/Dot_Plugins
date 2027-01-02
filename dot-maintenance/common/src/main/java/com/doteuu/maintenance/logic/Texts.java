package com.doteuu.maintenance.logic;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What players read. Times are in the server's own time zone. */
public final class Texts {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("M월 d일 HH:mm", Locale.ROOT);
    private static final int SUBTITLE = 40;
    public static final String SAFE_PLACE = "안전한 곳에 머물러 주십시오";

    private final ZoneId zone;

    public Texts(ZoneId zone) {
        this.zone = zone;
    }

    /** The last seconds are counted in the middle of the screen and nowhere else. */
    public static boolean counting(int seconds) {
        return seconds <= 10;
    }

    public String title(Event.Warning e) {
        return counting(e.seconds()) ? String.valueOf(e.seconds()) : e.window().kind().label + " " + span(e.seconds()) + " 전";
    }

    public String subtitle(Event.Warning e, int safePlace) {
        boolean safe = e.seconds() <= safePlace;
        if (counting(e.seconds())) {
            return e.window().kind().label + (safe ? " · " + SAFE_PLACE : "");
        }
        return safe ? SAFE_PLACE : line(e.window().message(), SUBTITLE);
    }

    public String chat(Event.Warning e, Instant now, int safePlace) {
        Window w = e.window();
        return span(e.seconds()) + " 뒤(" + clock(w.start(), now) + ")에 " + w.kind().label + "을 시작합니다."
            + (w.end() == null ? "" : " " + clock(w.end(), now) + "에 끝날 예정입니다.")
            + (e.seconds() <= safePlace ? " " + SAFE_PLACE + "." : "")
            + (w.message().isEmpty() ? "" : "\n" + w.message());
    }

    /** The screen of somebody who is sent out or kept out; the first line is the headline. */
    public List<String> closed(Window w, Instant now) {
        List<String> lines = new ArrayList<>();
        lines.add("지금은 " + w.kind().label + " 중입니다");
        lines.add("");
        if (!w.message().isEmpty()) {
            lines.add(w.message());
            lines.add("");
        }
        lines.add(end(w, now));
        return lines;
    }

    public String end(Window w, Instant now) {
        if (w.end() == null) {
            return "끝나는 시각은 아직 정해지지 않았습니다.";
        }
        long minutes = Math.max(1, (Duration.between(now, w.end()).toSeconds() + 59) / 60);
        return clock(w.end(), now) + "에 끝날 예정입니다. (약 " + span(minutes * 60) + " 뒤)";
    }

    /** The server's line in the server list. */
    public String motd(Window w, Instant now) {
        return w.kind().label + " 중입니다" + (w.end() == null ? "" : " · " + clock(w.end(), now) + "까지")
            + (w.message().isEmpty() ? "" : "\n" + line(w.message(), SUBTITLE));
    }

    String clock(Instant at, Instant now) {
        ZonedDateTime t = at.atZone(zone);
        return t.format(t.toLocalDate().equals(now.atZone(zone).toLocalDate()) ? TIME : DAY);
    }

    /** From two minutes on, odd seconds are left out. */
    static String span(long seconds) {
        long s = seconds >= 120 ? Math.round(seconds / 60.0) * 60 : seconds;
        List<String> parts = new ArrayList<>();
        if (s >= 3600) {
            parts.add(s / 3600 + "시간");
        }
        if (s % 3600 >= 60) {
            parts.add(s % 3600 / 60 + "분");
        }
        if (s % 60 > 0) {
            parts.add(s % 60 + "초");
        }
        return String.join(" ", parts);
    }

    private static String line(String text, int max) {
        String first = text.lines().findFirst().orElse("");
        return first.codePointCount(0, first.length()) <= max ? first : first.substring(0, first.offsetByCodePoints(0, max - 1)) + "…";
    }
}
