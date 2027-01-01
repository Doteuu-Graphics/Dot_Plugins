package com.doteuu.dotchat.mc.client;

import com.doteuu.dotchat.logic.Kind;
import com.google.common.collect.MapMaker;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.resources.PlayerSkin;

/** What Dot Chat knows about the messages in the chat, kept beside Minecraft's own records. */
public final class Lines {
    /**
     * @param skin    the face to draw, or null
     * @param arrived when it came in, for the animation
     */
    public record Info(Kind kind, Supplier<PlayerSkin> skin, long arrived) {
        static final Info UNKNOWN = new Info(Kind.NOTICE, null, 0);
    }

    private record Row(Info info, boolean first) {
    }

    private static final Map<GuiMessage, Info> MESSAGES = new MapMaker().weakKeys().makeMap();
    private static final Map<GuiMessage.Line, Row> ROWS = new MapMaker().weakKeys().makeMap();

    private Lines() {
    }

    public static void put(GuiMessage message, Info info) {
        MESSAGES.put(message, info);
    }

    public static Info of(GuiMessage message) {
        return MESSAGES.getOrDefault(message, Info.UNKNOWN);
    }

    public static void put(GuiMessage.Line line, GuiMessage message, boolean first) {
        ROWS.put(line, new Row(of(message), first));
    }

    public static Info of(GuiMessage.Line line) {
        Row row = ROWS.get(line);
        return row == null ? Info.UNKNOWN : row.info;
    }

    /** Only the first row of a message gets a face. */
    public static boolean isFirst(GuiMessage.Line line) {
        Row row = ROWS.get(line);
        return row != null && row.first;
    }
}
