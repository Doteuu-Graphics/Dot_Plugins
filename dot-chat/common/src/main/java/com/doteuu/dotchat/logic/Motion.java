package com.doteuu.dotchat.logic;

/** Timing of the animations. Times are milliseconds. */
public final class Motion {
    /** After this long a slide has covered about two thirds of its way. */
    private static final double TAU = 55;
    public static final long FADE_MS = 160;
    public static final long OPEN_MS = 180;

    private double offset;
    private long since;

    /** New lines push everything up: start that much lower and glide into place. */
    public void push(double pixels, double limit, long now) {
        offset = Math.min(limit, offset(now) + pixels);
        since = now;
    }

    public double offset(long now) {
        double left = offset * Math.exp(-Math.max(0, now - since) / TAU);
        return left < 0.25 ? 0 : left;
    }

    /** 0 to 1, quick at first and gentle at the end. */
    public static double ease(long elapsed, long duration) {
        double t = Math.min(1, Math.max(0, (double) elapsed / duration));
        return 1 - Math.pow(1 - t, 3);
    }
}
