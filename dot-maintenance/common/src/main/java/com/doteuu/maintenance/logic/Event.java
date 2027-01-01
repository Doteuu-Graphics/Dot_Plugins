package com.doteuu.maintenance.logic;

/** Something the players should be told. */
public sealed interface Event {
    Window window();

    /** It starts in so many seconds. */
    record Warning(Window window, int seconds) implements Event {
    }

    record Began(Window window) implements Event {
    }

    record Ended(Window window) implements Event {
    }

    /** It was announced and will not take place. */
    record CalledOff(Window window) implements Event {
    }
}
