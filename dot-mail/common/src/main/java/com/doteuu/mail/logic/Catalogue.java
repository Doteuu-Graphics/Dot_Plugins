package com.doteuu.mail.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/** {@code items.json}: what can be sent on this server. */
public final class Catalogue {
    private Catalogue() {
    }

    public record Entry(String id, String name, String nameEn, String source, int maxCount) {
    }

    /** False when the file says the same already; it is left as it is then. */
    public static boolean write(Path folder, String game, List<Entry> entries, Instant now) throws IOException {
        Path file = folder.resolve("items.json");
        JsonArray items = new JsonArray();
        for (Entry e : entries) {
            JsonObject j = new JsonObject();
            j.addProperty("id", e.id());
            j.addProperty("name", e.name());
            j.addProperty("nameEn", e.nameEn());
            j.addProperty("source", e.source());
            j.addProperty("maxCount", e.maxCount());
            items.add(j);
        }
        JsonObject o = new JsonObject();
        o.addProperty("schemaVersion", 1);
        o.addProperty("at", JsonFile.time(now));
        o.addProperty("game", game);
        o.add("items", items);
        try {
            JsonObject old = JsonFile.read(file);
            old.add("at", o.get("at"));
            if (old.equals(o)) {
                return false;
            }
        } catch (IOException | RuntimeException e) {
            // none yet, or not one of ours
        }
        JsonFile.write(file, o);
        return true;
    }
}
