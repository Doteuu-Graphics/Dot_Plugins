package com.doteuu.dotchat.logic;

import com.doteuu.dotchat.net.Payload.Hint;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/** Decides which tab a message belongs to and who wrote it. */
public final class Classifier {
    /** Somebody in the player list: the account name, and the name shown there when it differs. */
    public record Player(UUID id, String name, String shownName) {
    }

    /**
     * @param text         the line as it is shown
     * @param chatType     the chat type the server used, or null for a plain system message
     * @param key          the translation key the line starts with, or null
     * @param sender       who signed it, or null
     * @param senderName   the name the server gave with the chat type, or null
     */
    public record Message(String text, String chatType, String key, UUID sender, String senderName) {
    }

    public record Result(Kind kind, UUID sender) {
    }

    /** How far into a line the name may be: ranks and server names stand in front of it. */
    private static final int NAME_WITHIN = 48;
    private static final String ARROW = "\\s*(?:->|=>|→|➡|➜|⇒|»|>>|▶)\\s*";
    private static final String ME = "(?:me|you|나|저|당신)";
    private static final List<Pattern> WHISPERS = List.of(
        // [Steve -> me] hi
        Pattern.compile("^\\W{0,3}(?:\\S+ )?" + ME + ARROW + "\\S+.*", Pattern.CASE_INSENSITIVE),
        Pattern.compile("^\\W{0,3}[^:]{1,40}?" + ARROW + ME + "(?![\\p{L}\\p{N}_]).*", Pattern.CASE_INSENSITIVE),
        // From Steve: hi
        Pattern.compile("^\\W{0,3}(?:from|to) [^:]{1,32}:.*", Pattern.CASE_INSENSITIVE),
        // Steve whispers to you: hi
        Pattern.compile("^\\W{0,3}(?:\\S+ )?\\S+ (?:whispers?|messages?|tells?)(?: to)? \\S+:.*", Pattern.CASE_INSENSITIVE),
        // [귓속말] Steve: hi
        Pattern.compile("^.{0,24}(?:귓속말|귓말|개인 ?메시지|쪽지).*")
    );
    /** What may stand between a name and the words: a suffix, a closing bracket, then a separator. */
    private static final Pattern SAYS = Pattern.compile("^[^\\s:]{0,16}(?: [^\\s:]{1,12})?\\s*(?:[:>»›▶▷⟩〉|]|->|→)\\s*\\S.*");

    private Classifier() {
    }

    public static Result classify(Message message, Hint hint, Collection<Player> players) {
        UUID said = message.sender != null ? message.sender : byName(message.senderName, players);
        if (message.chatType != null) {
            Kind kind = ofChatType(message.chatType);
            if (kind == null) {
                kind = hint != null ? hint.kind() : Kind.PUBLIC;
            }
            return new Result(kind, said != null || hint == null ? said : hint.sender());
        }
        if (hint != null) {
            return new Result(hint.kind(), hint.sender());
        }
        String line = Fingerprint.normalize(message.text);
        Kind kind = ofKey(message.key);
        if (kind == Kind.NOTICE) {
            return new Result(Kind.NOTICE, null);
        }
        if (kind == Kind.WHISPER || WHISPERS.stream().anyMatch(p -> p.matcher(line).matches())) {
            return new Result(Kind.WHISPER, speaker(line, players, false));
        }
        UUID speaker = speaker(line, players, true);
        return new Result(kind != null || speaker != null ? Kind.PUBLIC : Kind.NOTICE, speaker);
    }

    private static Kind ofChatType(String type) {
        return switch (type) {
            case "minecraft:chat", "minecraft:emote_command", "minecraft:team_msg_command_incoming",
                "minecraft:team_msg_command_outgoing" -> Kind.PUBLIC;
            case "minecraft:msg_command_incoming", "minecraft:msg_command_outgoing" -> Kind.WHISPER;
            case "minecraft:say_command" -> Kind.NOTICE;
            default -> {
                // chat mods register their own types and name them after what they are
                String path = type.substring(type.indexOf(':') + 1).toLowerCase(Locale.ROOT);
                yield path.matches(".*(whisper|private|direct|msg|tell).*") ? Kind.WHISPER : null;
            }
        };
    }

    private static Kind ofKey(String key) {
        if (key == null) {
            return null;
        }
        if (key.startsWith("commands.message.display.")) {
            return Kind.WHISPER;
        }
        if (key.equals("chat.type.text") || key.equals("chat.type.emote") || key.startsWith("chat.type.team.")) {
            return Kind.PUBLIC;
        }
        // deaths, joins, advancements and command output carry other people's names too, but nobody said them
        return key.startsWith("death.") || key.startsWith("multiplayer.") || key.startsWith("commands.")
            || key.startsWith("chat.type.") ? Kind.NOTICE : null;
    }

    private static UUID byName(String name, Collection<Player> players) {
        if (name == null) {
            return null;
        }
        for (Player p : players) {
            if (name.equals(p.name) || name.equals(p.shownName)) {
                return p.id;
            }
        }
        return speaker(name, players, false);
    }

    /** The player named first in the line, the longest name when two start at the same place. */
    private static UUID speaker(String line, Collection<Player> players, boolean mustSpeak) {
        UUID found = null;
        int at = NAME_WITHIN + 1;
        int length = 0;
        for (Player p : players) {
            for (String name : p.shownName == null ? List.of(p.name) : List.of(p.name, p.shownName)) {
                // a shown name may have colours or spaces that the line has lost
                String plain = Fingerprint.normalize(name);
                int i = wordAt(line, plain);
                if (i < 0 || i > at || i == at && plain.length() <= length) {
                    continue;
                }
                if (!mustSpeak || SAYS.matcher(line.substring(i + plain.length())).matches()) {
                    found = p.id;
                    at = i;
                    length = plain.length();
                }
            }
        }
        return found;
    }

    private static int wordAt(String line, String name) {
        if (name.isEmpty()) {
            return -1;
        }
        for (int i = line.indexOf(name); i >= 0; i = line.indexOf(name, i + 1)) {
            boolean startsHere = i == 0 || !isNameLetter(line.charAt(i - 1));
            int end = i + name.length();
            if (startsHere && (end == line.length() || !isNameLetter(line.charAt(end)))) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isNameLetter(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
    }
}
