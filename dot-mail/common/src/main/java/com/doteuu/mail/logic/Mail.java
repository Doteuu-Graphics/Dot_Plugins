package com.doteuu.mail.logic;

import java.time.Instant;
import java.util.List;

/** One letter. {@code names} are as they were written; {@code expiresAt} may be null. */
public record Mail(String id, String from, String title, String body, boolean all, List<String> names, List<Attachment> items,
                   Instant sentAt, Instant expiresAt) {

    /** So many of one item. */
    public record Attachment(String id, int count) {
    }

    public boolean expired(Instant now) {
        return expiresAt != null && !expiresAt.isAfter(now);
    }
}
