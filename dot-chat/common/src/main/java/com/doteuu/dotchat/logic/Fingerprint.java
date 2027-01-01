package com.doteuu.dotchat.logic;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Stands for the words somebody typed without carrying them: the length and a hash. Servers send this next to a
 * message, so a muted player's words never reach other clients, and the client still finds the line they belong to.
 */
public record Fingerprint(int length, long hash) {
    /** Shorter texts turn up inside other messages by chance, so they only count at the very end of a line. */
    private static final int FREE_MATCH_LENGTH = 4;
    private static final int LONGEST_LINE = 2048;

    public static Fingerprint of(String typed) {
        String text = normalize(typed);
        return new Fingerprint(text.length(), hash(text));
    }

    /** True when the line a player sees contains the typed words. */
    public boolean isIn(String line) {
        String text = normalize(line);
        if (length <= 0 || text.length() < length || text.length() > LONGEST_LINE) {
            return false;
        }
        int end = text.length() - length;
        if (hash(text.substring(end)) == hash) {
            return true;
        }
        if (length >= FREE_MATCH_LENGTH) {
            for (int i = 0; i < end; i++) {
                if (hash(text.substring(i, i + length)) == hash) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Without colour codes and with single spaces, so both sides look at the same text. */
    static String normalize(String text) {
        return text.replaceAll("§.", "").replaceAll("\\s+", " ").trim();
    }

    private static long hash(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.wrap(digest).getLong();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
