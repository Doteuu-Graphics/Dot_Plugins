package com.doteuu.dotchat.logic;

import java.util.Arrays;

/** Which tab is open and how much nobody has looked at yet in the others. */
public final class Tabs {
    private final int[] unread = new int[Tab.values().length];
    private Tab current = Tab.ALL;

    public Tab current() {
        return current;
    }

    public void select(Tab tab) {
        current = tab;
        unread[tab.ordinal()] = 0;
    }

    public int unread(Tab tab) {
        return unread[tab.ordinal()];
    }

    /** A message came in. While the chat is closed every message is on screen, whatever tab it belongs to. */
    public void arrived(Kind kind, boolean open, boolean onlyPublic) {
        for (Tab tab : Tab.values()) {
            boolean seen = tab == Tab.ALL
                ? !open || current.shows(kind, onlyPublic)
                : open && tab == current;
            if (!seen && tab.shows(kind, onlyPublic)) {
                unread[tab.ordinal()]++;
            }
        }
    }

    public void clear() {
        Arrays.fill(unread, 0);
    }
}
