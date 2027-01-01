package com.doteuu.mail.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** A file in the outbox: a letter to send, or the id of one to take back. */
public record Order(String id, Mail mail) {
    static final int MAX_ITEMS = 27;
    static final int MAX_COUNT = 6400;
    private static final int MAX_TITLE = 60;
    private static final int MAX_BODY = 2000;
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{1,64}");

    /** It cannot be sent; the message says why, for the person who wrote it. */
    public static final class Refused extends Exception {
        Refused(String why) {
            super(why, null, false, false);
        }
    }

    /** From a newer server engine: left alone for a newer version of this mod. */
    static final class Newer extends Exception {
        Newer() {
            super("schemaVersion is newer than this version can read", null, false, false);
        }
    }

    /** @param file its name without {@code .json} */
    static Order parse(String json, String file, Predicate<String> exists, Instant now) throws Refused, Newer {
        try {
            JsonElement root = JsonParser.parseString(json.startsWith("\uFEFF") ? json.substring(1) : json);
            if (!root.isJsonObject()) {
                throw new Refused("not a JSON object");
            }
            JsonObject o = root.getAsJsonObject();
            if (!has(o, "schemaVersion") || o.get("schemaVersion").getAsInt() < 1) {
                throw new Refused("schemaVersion is missing");
            }
            if (o.get("schemaVersion").getAsInt() > 1) {
                throw new Newer();
            }
            String id = text(o, "id");
            if (!ID.matcher(id).matches()) {
                throw new Refused("no usable id");
            }
            String action = has(o, "action") ? text(o, "action") : "send";
            boolean cancel = action.equals("cancel");
            if (!cancel && !action.equals("send")) {
                throw new Refused("unknown action: " + action);
            }
            if (!file.equals(cancel ? id + ".cancel" : id)) {
                throw new Refused("the file is not named after its id");
            }
            return new Order(id, cancel ? null : mail(o, id, exists, now));
        } catch (RuntimeException e) { // wrong types, broken JSON, impossible times
            throw new Refused(String.valueOf(e.getMessage()));
        }
    }

    private static Mail mail(JsonObject o, String id, Predicate<String> exists, Instant now) throws Refused {
        JsonObject to = has(o, "to") ? o.getAsJsonObject("to") : new JsonObject();
        List<String> names = new ArrayList<>();
        for (JsonElement e : list(to, "names")) {
            String name = clean(e.getAsString()).replace("\n", "");
            if (!name.isEmpty()) {
                names.add(name);
            }
        }
        List<Mail.Attachment> items = new ArrayList<>();
        for (JsonElement e : list(o, "items")) {
            JsonObject i = e.getAsJsonObject();
            items.add(new Mail.Attachment(text(i, "id"), has(i, "count") ? i.get("count").getAsInt() : 1));
        }
        return check(new Mail(id, has(o, "from") ? clean(text(o, "from")).replace("\n", " ") : "", clean(text(o, "title")).replace("\n", " "),
            has(o, "body") ? clean(text(o, "body")) : "", has(to, "all") && to.get("all").getAsBoolean(), List.copyOf(names), List.copyOf(items),
            has(o, "sentAt") ? Instant.parse(text(o, "sentAt")) : now, has(o, "expiresAt") ? Instant.parse(text(o, "expiresAt")) : null), exists);
    }

    /** The same rules for every letter, wherever it comes from. */
    static Mail check(Mail m, Predicate<String> exists) throws Refused {
        if (m.title().isEmpty() || length(m.title()) > MAX_TITLE) {
            throw new Refused("the title must have 1 to " + MAX_TITLE + " characters");
        }
        if (length(m.body()) > MAX_BODY) {
            throw new Refused("the body has more than " + MAX_BODY + " characters");
        }
        if (!m.all() && m.names().isEmpty()) {
            throw new Refused("it is for nobody");
        }
        if (m.items().size() > MAX_ITEMS) {
            throw new Refused("more than " + MAX_ITEMS + " kinds of items");
        }
        for (Mail.Attachment a : m.items()) {
            if (!exists.test(a.id())) {
                throw new Refused("unknown item: " + a.id());
            }
            if (a.count() < 1 || a.count() > MAX_COUNT) {
                throw new Refused("the number of " + a.id() + " must be 1 to " + MAX_COUNT);
            }
        }
        return m;
    }

    /** Plain text: no formatting codes, no control characters but line breaks. */
    public static String clean(String text) {
        return text.replaceAll("[§\\p{Cntrl}&&[^\\n]]", "").strip();
    }

    private static int length(String s) {
        return s.codePointCount(0, s.length());
    }

    static boolean has(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull();
    }

    private static String text(JsonObject o, String key) throws Refused {
        if (!has(o, key)) {
            throw new Refused(key + " is missing");
        }
        return o.get(key).getAsString();
    }

    static JsonArray list(JsonObject o, String key) {
        return has(o, key) ? o.getAsJsonArray(key) : new JsonArray();
    }
}
