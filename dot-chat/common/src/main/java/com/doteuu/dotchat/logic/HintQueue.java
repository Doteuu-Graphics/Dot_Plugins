package com.doteuu.dotchat.logic;

import com.doteuu.dotchat.net.Payload.Hint;
import java.util.ArrayDeque;
import java.util.Iterator;

/** What the server said about messages that have not shown up yet. */
public final class HintQueue {
    static final long LIFETIME_MS = 3000;
    static final int LIMIT = 64;

    private record Waiting(Hint hint, long since) {
    }

    private final ArrayDeque<Waiting> waiting = new ArrayDeque<>();

    public void add(Hint hint, long now) {
        expire(now);
        // a proxy and the server behind it both report the same line
        if (waiting.stream().anyMatch(w -> w.hint.equals(hint))) {
            return;
        }
        if (waiting.size() >= LIMIT) {
            waiting.removeFirst();
        }
        waiting.addLast(new Waiting(hint, now));
    }

    /** The oldest hint that belongs to this line, taken out of the queue, or null. */
    public Hint take(String line, long now) {
        expire(now);
        for (Iterator<Waiting> it = waiting.iterator(); it.hasNext(); ) {
            Hint hint = it.next().hint;
            if (hint.text().isIn(line)) {
                it.remove();
                return hint;
            }
        }
        return null;
    }

    public void clear() {
        waiting.clear();
    }

    private void expire(long now) {
        waiting.removeIf(w -> now - w.since > LIFETIME_MS);
    }
}
