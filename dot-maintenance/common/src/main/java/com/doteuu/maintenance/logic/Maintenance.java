package com.doteuu.maintenance.logic;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;

/**
 * The maintenance of one server: reads the plan, keeps what was ordered by command, writes the state.
 * {@link #tick} and the commands belong to one thread; the questions may be asked from any.
 */
public final class Maintenance {
    private static final int MAX_FILE = 1 << 20;
    private static final Duration SHOWN_AHEAD = Duration.ofHours(24);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().serializeNulls().create();

    private final Path planFile;
    private final Path stateFile;
    private final Path ownFile;
    private final String version;
    private final Logger log;
    private final Watch watch = new Watch();

    private Plan plan = Plan.EMPTY;
    private String stamp = "";
    private boolean gone;
    private String error;
    private Instant looked;
    /** Ordered by command. */
    private final List<Window> own = new ArrayList<>();
    /** Windows of the plan that were ended by command, with the start they had; a new start counts again. */
    private final Map<String, Instant> ended = new HashMap<>();
    private JsonObject written;

    private record Now(Window active, Window next, Plan plan) {
    }

    private volatile Now now = new Now(null, null, Plan.EMPTY);

    /** @param folder the server's {@code dot} folder; @param ownFile where orders given by command are kept */
    public Maintenance(Path folder, Path ownFile, String version, Logger log) {
        this.planFile = folder.resolve("maintenance.json");
        this.stateFile = folder.resolve("maintenance-state.json");
        this.ownFile = ownFile;
        this.version = version;
        this.log = log;
        readOwn();
    }

    /** To be called often, twenty times a second if possible; the plan is looked at once a second. */
    public List<Event> tick(Instant at) {
        boolean look = looked == null || Duration.between(looked, at).abs().toMillis() >= 1000;
        if (look) {
            looked = at;
            readPlan();
        }
        List<Event> events = watch.tick(at);
        now = new Now(watch.active(), watch.next(), plan);
        if (look || !events.isEmpty()) {
            writeState(at);
        }
        return events;
    }

    // ---- questions ----

    public Window active() {
        return now.active;
    }

    public Window next() {
        return now.next;
    }

    public int safePlace() {
        return now.plan.safePlace();
    }

    public boolean mayStay(String name, boolean op) {
        Now n = now;
        return n.active == null || op && n.plan.ops() || n.plan.names().contains(name.toLowerCase(Locale.ROOT));
    }

    /** Adds what launchers want to know to the server's answer in the server list. True when something was added. */
    public boolean describe(JsonObject answer, Instant at, Texts texts) {
        Now n = now;
        Window w = n.active != null ? n.active
            : n.next != null && Duration.between(at, n.next.start()).compareTo(SHOWN_AHEAD) <= 0 ? n.next : null;
        if (w == null) {
            return false;
        }
        JsonObject o = new JsonObject();
        o.addProperty("schemaVersion", 1);
        o.addProperty("state", n.active != null ? "active" : "upcoming");
        o.addProperty("kind", w.kind().id);
        o.addProperty("now", time(at));
        o.addProperty("startsAt", time(w.start()));
        if (w.end() != null) {
            o.addProperty("endsAt", time(w.end()));
        }
        if (!w.message().isEmpty()) {
            o.addProperty("message", w.message());
        }
        answer.add("dotMaintenance", o);
        if (n.active != null) {
            JsonObject text = new JsonObject();
            text.addProperty("text", texts.motd(w, at));
            answer.add("description", text);
        }
        return true;
    }

    // ---- orders by command; the plan's own file is never changed ----

    /** Starts one without an end, now or later; an earlier order that has not begun is replaced. */
    public Window order(Instant at, Instant start, String message) {
        own.removeIf(w -> w.start().isAfter(at));
        Window w = new Window("command-" + at.toEpochMilli(), Kind.EMERGENCY, start, null, Plan.clean(message));
        own.add(w);
        changed();
        return w;
    }

    /** Ends what is going on, or takes back an order that has not begun. The window it was about, or null. */
    public Window end(Instant at) {
        Window found = null;
        for (Window w : windows()) {
            boolean mine = own.contains(w);
            if (w.covers(at) || mine && watch.active() == null) {
                if (mine) {
                    own.remove(w);
                } else {
                    ended.put(w.id(), w.start());
                }
                found = found == null || w.covers(at) && w.endsLaterThan(found) ? w : found;
            }
        }
        if (found != null) {
            changed();
        }
        return found;
    }

    private List<Window> windows() {
        List<Window> all = new ArrayList<>(own);
        plan.windows().stream().filter(w -> !w.start().equals(ended.get(w.id()))).forEach(all::add);
        return all;
    }

    private void changed() {
        watch.use(windows(), plan.warnings());
        JsonObject o = new JsonObject();
        JsonArray list = new JsonArray();
        for (Window w : own) {
            JsonObject j = new JsonObject();
            j.addProperty("id", w.id());
            j.addProperty("kind", w.kind().id);
            j.addProperty("startsAt", w.start().toString());
            j.addProperty("message", w.message());
            list.add(j);
        }
        JsonObject off = new JsonObject();
        ended.forEach((id, start) -> off.addProperty(id, start.toString()));
        o.add("ordered", list);
        o.add("ended", off);
        try {
            write(ownFile, o);
        } catch (IOException e) {
            log.error("could not keep the maintenance command, it is forgotten when the server restarts", e);
        }
    }

    private void readOwn() {
        try {
            JsonObject o = JsonParser.parseString(Files.readString(ownFile)).getAsJsonObject();
            for (JsonElement e : o.getAsJsonArray("ordered")) {
                own.add(Plan.window(e.getAsJsonObject()));
            }
            o.getAsJsonObject("ended").entrySet().forEach(e -> ended.put(e.getKey(), Instant.parse(e.getValue().getAsString())));
        } catch (NoSuchFileException e) {
            // nothing was ever ordered
        } catch (IOException | RuntimeException | Plan.Unreadable e) {
            log.error("could not read {}, maintenance started by command is over", ownFile, e);
        }
        watch.use(windows(), plan.warnings());
    }

    // ---- files ----

    private void readPlan() {
        String json;
        try {
            BasicFileAttributes a = Files.readAttributes(planFile, BasicFileAttributes.class);
            String seen = a.lastModifiedTime() + "/" + a.size();
            gone = false;
            if (seen.equals(stamp)) {
                return;
            }
            if (a.size() > MAX_FILE) {
                stamp = seen;
                refuse("the file is too large");
                return;
            }
            json = new String(Files.readAllBytes(planFile), StandardCharsets.UTF_8);
            stamp = seen;
        } catch (NoSuchFileException e) {
            // it may be missing for a moment while it is replaced
            if (gone && !stamp.isEmpty()) {
                stamp = "";
                use(Plan.EMPTY);
            }
            gone = true;
            return;
        } catch (IOException e) {
            return; // in use by whoever writes it; looked at again in a second
        }
        try {
            use(Plan.parse(json.startsWith("\uFEFF") ? json.substring(1) : json));
        } catch (Plan.Unreadable e) {
            refuse(e.getMessage());
        }
    }

    private void use(Plan plan) {
        this.plan = plan;
        error = null;
        ended.keySet().removeIf(id -> plan.windows().stream().noneMatch(w -> w.id().equals(id)));
        watch.use(windows(), plan.warnings());
        written = null; // every reading is answered
    }

    private void refuse(String why) {
        error = why;
        written = null;
        log.warn("maintenance.json cannot be used, the plan stays as it was: {}", why);
    }

    private void writeState(Instant at) {
        JsonObject o = new JsonObject();
        o.addProperty("schemaVersion", 1);
        o.addProperty("addon", "dot-maintenance");
        o.addProperty("version", version);
        o.addProperty("active", watch.active() == null ? null : watch.active().id());
        o.addProperty("next", watch.next() == null ? null : watch.next().id());
        o.addProperty("error", error);
        if (Objects.equals(o, written)) {
            return;
        }
        JsonObject dated = o.deepCopy();
        dated.addProperty("at", time(at));
        try {
            write(stateFile, dated);
            written = o;
        } catch (IOException e) {
            log.warn("could not write {}: {}", stateFile, e.toString());
        }
    }

    private static void write(Path file, JsonObject json) throws IOException {
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        // on the disk before it takes the old one's place: a power cut must not leave an empty file
        Files.write(tmp, (GSON.toJson(json) + "\n").getBytes(StandardCharsets.UTF_8),
            StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE, StandardOpenOption.SYNC);
        Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String time(Instant at) {
        return at.truncatedTo(ChronoUnit.SECONDS).toString();
    }
}
