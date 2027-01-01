package com.doteuu.dotchat.mc.client;

import com.doteuu.dotchat.logic.Placement;
import com.doteuu.dotchat.mc.DotChat;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** What the player chose, in {@code config/dot-chat.json}. */
public final class ChatConfig {
    public enum Hangul {
        /** The Windows input method; the built-in one elsewhere. */
        AUTO,
        /** Always the built-in two-set layout. */
        BUILT_IN,
        OFF
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public boolean heads = true;
    public boolean animations = true;
    public boolean tabs = true;
    /** The first tab shows only what players say to everyone, instead of everything. */
    public boolean publicOnly = false;
    public Hangul hangul = Hangul.AUTO;
    /** Null while the window is where Minecraft puts it. */
    public Double x;
    public Double y;

    public Placement placement() {
        return x == null || y == null ? null : new Placement(x, y);
    }

    public void place(Placement placement) {
        x = placement == null ? null : placement.x();
        y = placement == null ? null : placement.y();
    }

    private static Path file() {
        return DotChat.platform().configDir().resolve("dot-chat.json");
    }

    static ChatConfig load() {
        try {
            if (Files.exists(file())) {
                ChatConfig read = GSON.fromJson(Files.readString(file()), ChatConfig.class);
                if (read != null) {
                    if (read.hangul == null) {
                        read.hangul = Hangul.AUTO;
                    }
                    return read;
                }
            }
        } catch (IOException | JsonParseException e) {
            DotChat.LOG.warn("Could not read {}, using the defaults", file().getFileName(), e);
        }
        return new ChatConfig();
    }

    public void save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), GSON.toJson(this));
        } catch (IOException e) {
            DotChat.LOG.warn("Could not save {}", file().getFileName(), e);
        }
    }
}
