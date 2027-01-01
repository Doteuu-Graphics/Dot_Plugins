package com.doteuu.maintenance.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** What {@code maintenance.json} says. {@code names} are in lower case; {@code warnings} are seconds, longest first. */
public record Plan(List<Window> windows, boolean ops, Set<String> names, List<Integer> warnings, int safePlace) {
    public static final Plan EMPTY = new Plan(List.of(), true, Set.of(),
        List.of(3600, 1800, 600, 300, 180, 60, 30, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1), 300);

    static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final int MAX_WINDOWS = 64;
    private static final int MAX_MESSAGE = 500;

    /** The file cannot be used; the message says why, for the person who wrote it. */
    public static final class Unreadable extends Exception {
        Unreadable(String why) {
            super(why, null, false, false);
        }
    }

    public static Plan parse(String json) throws Unreadable {
        try {
            JsonElement root = JsonParser.parseString(json);
            if (!root.isJsonObject()) {
                throw new Unreadable("not a JSON object");
            }
            return read(root.getAsJsonObject());
        } catch (RuntimeException e) { // wrong types, broken JSON, impossible times
            throw new Unreadable(String.valueOf(e.getMessage()));
        }
    }

    private static Plan read(JsonObject root) throws Unreadable {
        JsonElement version = root.get("schemaVersion");
        if (version == null || version.getAsInt() < 1) {
            throw new Unreadable("schemaVersion is missing");
        }
        if (version.getAsInt() > 1) {
            throw new Unreadable("schemaVersion " + version.getAsInt() + " is newer than this version can read");
        }
        List<Window> windows = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (JsonElement e : list(root, "windows")) {
            Window w = window(e.getAsJsonObject());
            if (!ids.add(w.id())) {
                throw new Unreadable("two windows are called " + w.id());
            }
            windows.add(w);
        }
        if (windows.size() > MAX_WINDOWS) {
            throw new Unreadable("more than " + MAX_WINDOWS + " windows");
        }
        windows.sort(Comparator.comparing(Window::start));

        JsonObject allow = has(root, "allow") ? root.getAsJsonObject("allow") : new JsonObject();
        Set<String> names = new HashSet<>();
        list(allow, "names").forEach(n -> names.add(n.getAsString().trim().toLowerCase(Locale.ROOT)));
        List<Integer> warnings = EMPTY.warnings;
        if (has(root, "warnSeconds")) {
            warnings = new ArrayList<>();
            for (JsonElement e : root.getAsJsonArray("warnSeconds")) {
                warnings.add(e.getAsInt());
            }
            warnings = warnings.stream().filter(s -> s > 0).distinct().sorted(Comparator.reverseOrder()).toList();
        }
        return new Plan(List.copyOf(windows), !has(allow, "ops") || allow.get("ops").getAsBoolean(), Set.copyOf(names), warnings,
            has(root, "safePlaceSeconds") ? root.get("safePlaceSeconds").getAsInt() : EMPTY.safePlace);
    }

    static Window window(JsonObject o) throws Unreadable {
        String id = has(o, "id") ? o.get("id").getAsString() : "";
        if (!ID.matcher(id).matches()) {
            throw new Unreadable("a window has no usable id");
        }
        if (!has(o, "startsAt")) {
            throw new Unreadable(id + " has no startsAt");
        }
        Instant start = Instant.parse(o.get("startsAt").getAsString());
        Instant end = has(o, "endsAt") ? Instant.parse(o.get("endsAt").getAsString()) : null;
        if (end != null && !end.isAfter(start)) {
            throw new Unreadable(id + " ends before it starts");
        }
        String message = has(o, "message") ? clean(o.get("message").getAsString()) : "";
        return new Window(id, Kind.of(has(o, "kind") ? o.get("kind").getAsString() : ""), start, end, message);
    }

    /** Plain text: no formatting codes, no control characters but line breaks. */
    public static String clean(String text) {
        String plain = text.replaceAll("[§\\p{Cntrl}&&[^\\n]]", "").strip();
        return plain.codePointCount(0, plain.length()) <= MAX_MESSAGE ? plain : plain.substring(0, plain.offsetByCodePoints(0, MAX_MESSAGE));
    }

    private static boolean has(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull();
    }

    private static JsonArray list(JsonObject o, String key) {
        return has(o, key) ? o.getAsJsonArray(key) : new JsonArray();
    }
}
