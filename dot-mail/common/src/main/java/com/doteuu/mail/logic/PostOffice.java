package com.doteuu.mail.logic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.slf4j.Logger;

/**
 * Every letter of one server and who it is for. Used from the server's own thread only.
 *
 * <p>What a player has taken is not decided here but in {@link Taken}; the lists of readers and takers kept with a letter
 * are only for the numbers the server engine shows.
 */
public final class PostOffice {
    private static final int MAX_FILE = 1 << 20;
    private static final int SHOWN = 200;
    private static final int FAILURES = 20;
    private static final Duration STATE_PAUSE = Duration.ofSeconds(5);

    private static final class Letter {
        final Mail mail;
        boolean cancelled;
        /** For a name in lower case the player it turned out to be; who takes over the name later gets nothing. */
        final Map<String, UUID> owners = new HashMap<>();
        final Set<UUID> readers = new HashSet<>();
        final Set<UUID> takers = new HashSet<>();

        Letter(Mail mail) {
            this.mail = mail;
        }

        boolean isFor(UUID player) {
            return mail.all() || owners.containsValue(player);
        }
    }

    private record Failure(String id, String reason, Instant at) {
    }

    private final Path outbox;
    private final Path stateFile;
    private final Path store;
    private final String version;
    private final Predicate<String> exists;
    private final Logger log;

    /** Oldest first. */
    private final Map<String, Letter> letters = new LinkedHashMap<>();
    /** Ids of letters that are no longer kept. None of them is ever sent again. */
    private final Set<String> gone = new HashSet<>();
    private final Map<String, UUID> people = new HashMap<>();
    private final List<Failure> failures = new ArrayList<>();
    private final Set<String> tooNew = new HashSet<>();
    private boolean unsaved;
    private boolean news = true;
    private Instant told;

    /**
     * @param folder the server's {@code dot} folder
     * @param store  the file with every letter, inside the world's folder
     * @param exists whether this server has an item
     * @throws IOException when the store is there but cannot be read; going on would lose letters
     */
    public PostOffice(Path folder, Path store, String version, Predicate<String> exists, Logger log) throws IOException {
        this.outbox = folder.resolve("mail/outbox");
        this.stateFile = folder.resolve("mail/state.json");
        this.store = store;
        this.version = version;
        this.exists = exists;
        this.log = log;
        read();
    }

    // ---- players ----

    /** To be called whenever somebody comes in: letters to a name find their person. */
    public void joined(UUID player, String name) {
        String key = name.toLowerCase(Locale.ROOT);
        if (!player.equals(people.put(key, player))) {
            unsaved = true;
        }
        for (Letter l : letters.values()) {
            if (wants(l, key) && l.owners.putIfAbsent(key, player) == null) {
                unsaved = true;
            }
        }
    }

    private static boolean wants(Letter l, String key) {
        return l.mail.names().stream().anyMatch(n -> n.toLowerCase(Locale.ROOT).equals(key));
    }

    /** What is in this player's mailbox, newest first. */
    public List<Mail> mailbox(UUID player, Instant now) {
        List<Mail> mails = new ArrayList<>();
        for (Letter l : letters.values()) {
            if (!l.cancelled && !l.mail.expired(now) && l.isFor(player)) {
                mails.add(0, l.mail);
            }
        }
        return mails;
    }

    /** Ids a player's own record need not remember any more. */
    public Set<String> gone() {
        return gone;
    }

    /**
     * For a player whose own record is missing altogether, as after the server ran without this mod: what is known here
     * of their letters. Somebody who has emptied a letter must not get its items a second time.
     */
    public Taken remembered(UUID player) {
        Taken taken = Taken.NOTHING;
        for (Letter l : letters.values()) {
            if (l.readers.contains(player)) {
                taken = taken.reading(l.mail);
            }
            if (l.takers.contains(player)) {
                taken = taken.taking(l.mail, l.mail.items().stream().map(Mail.Attachment::count).toList());
            }
        }
        return taken;
    }

    /** Brings the numbers in line with what the player's own record says. */
    public void count(UUID player, Taken taken) {
        for (Letter l : letters.values()) {
            if (l.isFor(player)) {
                boolean read = set(l.readers, player, taken.hasRead(l.mail));
                boolean took = set(l.takers, player, !l.mail.items().isEmpty() && taken.empty(l.mail));
                if (read || took) {
                    news = unsaved = true;
                }
            }
        }
    }

    private static boolean set(Set<UUID> set, UUID player, boolean in) {
        return in ? set.add(player) : set.remove(player);
    }

    // ---- letters ----

    /** Sends a letter written inside the game. */
    public void send(Mail mail, Instant now) throws Order.Refused, IOException {
        Order.check(mail, exists);
        if (letters.containsKey(mail.id()) || gone.contains(mail.id())) {
            throw new Order.Refused("sent already");
        }
        add(mail);
        try {
            save();
        } catch (IOException e) {
            letters.remove(mail.id());
            throw e;
        }
    }

    /** Takes in what the server engine has put into the outbox; the letters that are new. To be called about once a second. */
    public List<Mail> collect(Instant now) {
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> found = Files.newDirectoryStream(outbox, "*.json")) {
            found.forEach(files::add);
        } catch (NoSuchFileException | NotDirectoryException e) {
            return List.of();
        } catch (IOException | java.nio.file.DirectoryIteratorException e) {
            log.warn("could not look into the outbox: {}", e.toString());
            return List.of();
        }
        files.sort(Comparator.comparing(p -> p.getFileName().toString()));
        List<Mail> fresh = new ArrayList<>();
        List<String> cancelled = new ArrayList<>();
        List<Path> done = new ArrayList<>();
        for (Path file : files) {
            String name = file.getFileName().toString().replaceFirst("\\.json$", "");
            try {
                if (Files.size(file) > MAX_FILE) {
                    throw new Order.Refused("the file is too large");
                }
                Order order = Order.parse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), name, exists, now);
                if (order.mail() == null) {
                    cancelled.add(order.id());
                } else if (!letters.containsKey(order.id()) && !gone.contains(order.id())) {
                    add(order.mail());
                    fresh.add(order.mail());
                }
                done.add(file);
            } catch (Order.Newer e) {
                if (tooNew.add(name)) {
                    log.warn("{} stays in the outbox: {}", file.getFileName(), e.getMessage());
                }
            } catch (Order.Refused e) {
                log.warn("{} was not sent: {}", file.getFileName(), e.getMessage());
                failures.removeIf(f -> f.id.equals(name));
                failures.add(0, new Failure(name, e.getMessage(), now));
                while (failures.size() > FAILURES) {
                    failures.remove(failures.size() - 1);
                }
                news = unsaved = true;
                done.add(file);
            } catch (IOException e) {
                // in use, or gone already; looked at again in a second
            }
        }
        // after the letters, whatever the files are called: one may be sent and taken back while the server is off
        for (String id : cancelled) {
            Letter l = letters.get(id);
            if (l != null && !l.cancelled) {
                l.cancelled = true;
                news = unsaved = true;
            }
        }
        if (done.isEmpty()) {
            return List.of();
        }
        if (unsaved) {
            try {
                save();
            } catch (IOException e) {
                // the files stay, and everything is done again in a second
                log.error("could not keep new mail, trying again", e);
                fresh.forEach(m -> letters.remove(m.id()));
                return List.of();
            }
        }
        for (Path file : done) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException e) {
                log.warn("could not remove {} from the outbox yet", file.getFileName()); // known by its id, so nothing is sent twice
            }
        }
        fresh.removeIf(m -> letters.get(m.id()).cancelled || m.expired(now));
        return fresh;
    }

    private void add(Mail mail) {
        Letter l = new Letter(mail);
        for (String name : mail.names()) {
            String key = name.toLowerCase(Locale.ROOT);
            UUID known = people.get(key);
            if (known != null) {
                l.owners.put(key, known);
            }
        }
        letters.put(mail.id(), l);
        news = unsaved = true;
    }

    // ---- files ----

    /** With the world, so that the numbers fit it. New letters do not wait for this. */
    public void saveIfNeeded() {
        if (unsaved) {
            try {
                save();
            } catch (IOException e) {
                log.error("could not save the mail, trying again with the next save", e);
            }
        }
    }

    private void save() throws IOException {
        JsonObject o = new JsonObject();
        o.addProperty("schemaVersion", 1);
        JsonArray list = new JsonArray();
        for (Letter l : letters.values()) {
            JsonObject j = json(l.mail);
            j.addProperty("cancelled", l.cancelled);
            JsonObject owners = new JsonObject();
            l.owners.forEach((name, id) -> owners.addProperty(name, id.toString()));
            j.add("owners", owners);
            j.add("readers", ids(l.readers));
            j.add("takers", ids(l.takers));
            list.add(j);
        }
        o.add("mails", list);
        JsonArray old = new JsonArray();
        gone.stream().sorted().forEach(old::add);
        o.add("gone", old);
        JsonObject known = new JsonObject();
        people.forEach((name, id) -> known.addProperty(name, id.toString()));
        o.add("people", known);
        o.add("failed", failed());
        JsonFile.write(store, o);
        unsaved = false;
    }

    private void read() throws IOException {
        JsonObject o;
        try {
            o = JsonFile.read(store);
            for (JsonElement e : Order.list(o, "mails")) {
                JsonObject j = e.getAsJsonObject();
                Letter l = new Letter(mail(j));
                l.cancelled = j.get("cancelled").getAsBoolean();
                j.getAsJsonObject("owners").entrySet().forEach(x -> l.owners.put(x.getKey(), UUID.fromString(x.getValue().getAsString())));
                j.getAsJsonArray("readers").forEach(x -> l.readers.add(UUID.fromString(x.getAsString())));
                j.getAsJsonArray("takers").forEach(x -> l.takers.add(UUID.fromString(x.getAsString())));
                letters.put(l.mail.id(), l);
            }
            Order.list(o, "gone").forEach(x -> gone.add(x.getAsString()));
            o.getAsJsonObject("people").entrySet().forEach(x -> people.put(x.getKey(), UUID.fromString(x.getValue().getAsString())));
            for (JsonElement e : Order.list(o, "failed")) {
                JsonObject j = e.getAsJsonObject();
                failures.add(new Failure(j.get("id").getAsString(), j.get("reason").getAsString(), Instant.parse(j.get("at").getAsString())));
            }
        } catch (NoSuchFileException e) {
            // no mail yet
        } catch (RuntimeException e) {
            throw new IOException(store + " is damaged", e);
        }
    }

    /** Tells the server engine what became of the letters, every five seconds at most. */
    public void tell(Instant now) {
        if (!news || told != null && Duration.between(told, now).abs().compareTo(STATE_PAUSE) < 0) {
            return;
        }
        told = now;
        tidy(now);
        JsonObject o = new JsonObject();
        o.addProperty("schemaVersion", 1);
        o.addProperty("addon", "dot-mail");
        o.addProperty("version", version);
        o.addProperty("at", JsonFile.time(now));
        List<Letter> newest = new ArrayList<>(letters.values());
        java.util.Collections.reverse(newest);
        JsonArray list = new JsonArray();
        for (Letter l : newest.subList(0, Math.min(SHOWN, newest.size()))) {
            JsonObject j = json(l.mail);
            j.addProperty("read", l.readers.size());
            j.addProperty("claimed", l.takers.size());
            j.addProperty("cancelled", l.cancelled);
            list.add(j);
        }
        o.add("mails", list);
        o.add("failed", failed());
        try {
            JsonFile.write(stateFile, o);
            news = false;
        } catch (IOException e) {
            log.warn("could not write {}: {}", stateFile, e.toString());
        }
    }

    /** The server stops: what is new is told now, or never. */
    public void close(Instant now) {
        saveIfNeeded();
        told = null;
        tell(now);
        saveIfNeeded();
    }

    /** Forgets the oldest letters nobody can open any more, once there are more than are shown. */
    private void tidy(Instant now) {
        int tooMany = letters.size() - SHOWN;
        for (Letter l : List.copyOf(letters.values())) {
            if (tooMany > 0 && (l.cancelled || l.mail.expired(now))) {
                letters.remove(l.mail.id());
                gone.add(l.mail.id());
                unsaved = true;
                tooMany--;
            }
        }
    }

    private JsonArray failed() {
        JsonArray list = new JsonArray();
        for (Failure f : failures) {
            JsonObject j = new JsonObject();
            j.addProperty("id", f.id);
            j.addProperty("reason", f.reason);
            j.addProperty("at", JsonFile.time(f.at));
            list.add(j);
        }
        return list;
    }

    private static JsonArray ids(Set<UUID> ids) {
        JsonArray list = new JsonArray();
        ids.forEach(id -> list.add(id.toString()));
        return list;
    }

    private static JsonObject json(Mail m) {
        JsonObject o = new JsonObject();
        o.addProperty("id", m.id());
        o.addProperty("title", m.title());
        o.addProperty("from", m.from());
        o.addProperty("body", m.body());
        JsonObject to = new JsonObject();
        to.addProperty("all", m.all());
        JsonArray names = new JsonArray();
        m.names().forEach(names::add);
        to.add("names", names);
        o.add("to", to);
        JsonArray items = new JsonArray();
        for (Mail.Attachment a : m.items()) {
            JsonObject i = new JsonObject();
            i.addProperty("id", a.id());
            i.addProperty("count", a.count());
            items.add(i);
        }
        o.add("items", items);
        o.addProperty("sentAt", JsonFile.time(m.sentAt()));
        if (m.expiresAt() != null) {
            o.addProperty("expiresAt", JsonFile.time(m.expiresAt()));
        }
        return o;
    }

    /** A letter that was checked when it was sent; its items may have left the game since. */
    private static Mail mail(JsonObject o) {
        List<Mail.Attachment> items = new ArrayList<>();
        for (JsonElement e : o.getAsJsonArray("items")) {
            items.add(new Mail.Attachment(e.getAsJsonObject().get("id").getAsString(), e.getAsJsonObject().get("count").getAsInt()));
        }
        List<String> names = new ArrayList<>();
        o.getAsJsonObject("to").getAsJsonArray("names").forEach(n -> names.add(n.getAsString()));
        return new Mail(o.get("id").getAsString(), o.get("from").getAsString(), o.get("title").getAsString(), o.get("body").getAsString(),
            o.getAsJsonObject("to").get("all").getAsBoolean(), List.copyOf(names), List.copyOf(items), Instant.parse(o.get("sentAt").getAsString()),
            Order.has(o, "expiresAt") ? Instant.parse(o.get("expiresAt").getAsString()) : null);
    }
}
