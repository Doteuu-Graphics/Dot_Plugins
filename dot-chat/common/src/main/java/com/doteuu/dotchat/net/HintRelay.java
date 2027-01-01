package com.doteuu.dotchat.net;

import com.doteuu.dotchat.logic.CommandHint;
import com.doteuu.dotchat.logic.Fingerprint;
import com.doteuu.dotchat.logic.Kind;
import com.doteuu.dotchat.net.Payload.Hint;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * The server half, the same for the mods, the Paper plugin and the Velocity plugin: it is told about chat and commands
 * before they happen and sends hints to the players whose game has Dot Chat. Nobody else gets anything.
 */
public final class HintRelay {
    private final BiConsumer<UUID, byte[]> send;
    private final Set<UUID> listening = ConcurrentHashMap.newKeySet();
    private final Map<UUID, UUID> lastPartner = new ConcurrentHashMap<>();

    public HintRelay(BiConsumer<UUID, byte[]> send) {
        this.send = send;
    }

    /** Bytes from a player on the channel. */
    public void received(UUID player, byte[] bytes) {
        if (Payload.decode(bytes).orElse(null) instanceof Payload.Hello) {
            listening.add(player);
            send.accept(player, new Payload.Hello().encode());
        }
    }

    public void left(UUID player) {
        listening.remove(player);
        lastPartner.remove(player);
    }

    public void chat(UUID sender, String text, Collection<UUID> everyone) {
        tell(everyone, Kind.PUBLIC, sender, text);
    }

    /** @param find a player by the name typed in the command, or null */
    public void command(UUID sender, String line, Function<String, UUID> find, Collection<UUID> everyone) {
        CommandHint hint = CommandHint.parse(line).orElse(null);
        if (hint == null) {
            return;
        }
        if (hint.kind() == Kind.NOTICE) {
            tell(everyone, Kind.NOTICE, sender, hint.text());
            return;
        }
        // a whisper is only ever mentioned to the two it is between
        UUID partner = hint.target() == null ? lastPartner.get(sender) : find.apply(hint.target());
        if (partner == null) {
            tell(List.of(sender), Kind.WHISPER, sender, hint.text());
            return;
        }
        lastPartner.put(sender, partner);
        lastPartner.put(partner, sender);
        tell(new LinkedHashSet<>(List.of(sender, partner)), Kind.WHISPER, sender, hint.text());
    }

    private void tell(Collection<UUID> players, Kind kind, UUID sender, String text) {
        Fingerprint print = Fingerprint.of(text);
        if (print.length() == 0 || listening.isEmpty()) {
            return;
        }
        byte[] bytes = new Hint(kind, sender, print).encode();
        for (UUID player : players) {
            if (listening.contains(player)) {
                send.accept(player, bytes);
            }
        }
    }
}
