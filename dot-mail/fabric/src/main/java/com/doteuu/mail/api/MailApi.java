package com.doteuu.mail.api;

import com.doteuu.mail.fabric.DotMail;
import java.time.Instant;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The mailboxes for other mods on the same server, for example to draw them on a screen of their own.
 * Everything here belongs to the server's own thread. Ask {@code isModLoaded("dot_mail")} before touching this class.
 */
public interface MailApi {
    static MailApi get() {
        return DotMail.API;
    }

    /** What is in the player's mailbox, newest first. */
    List<Letter> letters(ServerPlayer player);

    /** How many letters the player has not opened. */
    int unread(ServerPlayer player);

    /** Marks a letter as read; false when there is no such letter in the mailbox. */
    boolean read(ServerPlayer player, String id);

    /** Moves as many of the letter's items into the inventory as there is room for; the rest stays in the letter. */
    Claim claim(ServerPlayer player, String id);

    /** The same for every letter, oldest first. */
    Claim claimAll(ServerPlayer player);

    /** Told for every online player who gets a new letter. */
    void onArrival(BiConsumer<ServerPlayer, Letter> listener);

    /** {@code from} and {@code body} may be empty, {@code expiresAt} may be null. */
    record Letter(String id, String from, String title, String body, Instant sentAt, Instant expiresAt, boolean read, List<Attached> items) {
        /** Whether there are items left to take. */
        public boolean waiting() {
            return items.stream().anyMatch(i -> i.left > 0);
        }
    }

    record Attached(String id, int count, int left) {
    }

    /**
     * @param given   how many items went into the inventory
     * @param left    how many are still in the letters asked for
     * @param problem why not everything was given, in Korean for the player, or null
     */
    record Claim(int given, int left, String problem) {
    }
}
