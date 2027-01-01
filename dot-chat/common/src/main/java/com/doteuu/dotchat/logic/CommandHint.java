package com.doteuu.dotchat.logic;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * A command that sends a message, taken apart.
 *
 * @param target the player it goes to; null for a reply, which goes to whoever was talked to last
 */
public record CommandHint(Kind kind, String target, String text) {
    private static final Set<String> TELL = Set.of("msg", "tell", "w", "whisper", "m", "t", "pm", "dm", "message",
        "emsg", "etell", "ewhisper", "epm", "귓", "귓말", "귓속말", "속삭임", "쪽지");
    private static final Set<String> REPLY = Set.of("r", "reply", "er", "ereply", "답", "답장");
    private static final Set<String> ANNOUNCE = Set.of("say", "broadcast", "bc", "ebroadcast", "ebc", "bcast", "announce",
        "alert", "공지", "방송", "전체공지");

    /** @param line the command, with or without the slash */
    public static Optional<CommandHint> parse(String line) {
        String[] words = line.strip().split("\\s+", 2);
        String name = name(line);
        if (words.length < 2) {
            return Optional.empty();
        }
        if (REPLY.contains(name)) {
            return Optional.of(new CommandHint(Kind.WHISPER, null, words[1]));
        }
        if (ANNOUNCE.contains(name)) {
            return Optional.of(new CommandHint(Kind.NOTICE, null, words[1]));
        }
        if (TELL.contains(name)) {
            String[] rest = words[1].split("\\s+", 2);
            if (rest.length == 2) {
                return Optional.of(new CommandHint(Kind.WHISPER, rest[0], rest[1]));
            }
        }
        return Optional.empty();
    }

    /** The bare command name: {@code /essentials:msg Steve hi} is {@code msg}. */
    private static String name(String line) {
        String first = line.strip().split("\\s+", 2)[0];
        if (first.startsWith("/")) {
            first = first.substring(1);
        }
        return first.substring(first.indexOf(':') + 1).toLowerCase(Locale.ROOT);
    }
}
