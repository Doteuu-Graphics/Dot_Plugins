package com.doteuu.dotchat.logic;

/**
 * Where the chat window is. Kept as shares of the free room instead of pixels, so it stays in the same corner and on
 * screen when the game window, the GUI scale or the chat size changes.
 *
 * @param x 0 is the left edge, 1 the right edge
 * @param y where the lower edge is: 0 is the top of the screen, 1 as low as it can go. Messages grow upwards, so near
 *          the top the window moves down as it fills
 */
public record Placement(double x, double y) {
    /** All in GUI pixels. {@code height} is how much of the window is filled, {@code below} is what must stay free under the window: the tab bar and the input line. */
    public record Space(int screenWidth, int screenHeight, int width, int height, int below) {
        int freeX() {
            return Math.max(0, screenWidth - width);
        }

        int lowest() {
            return screenHeight - below;
        }

        int highest() {
            return Math.min(height, lowest());
        }
    }

    public Placement {
        x = clamp(x);
        y = clamp(y);
    }

    /** Left edge of the window. */
    public int left(Space s) {
        return (int) Math.round(x * s.freeX());
    }

    /** Bottom edge of the window; messages grow upwards from here. */
    public int bottom(Space s) {
        return Math.max(s.highest(), (int) Math.round(y * s.lowest()));
    }

    /** The placement that puts the window there, as close as the screen allows. */
    public static Placement at(int left, int bottom, Space s) {
        return new Placement(s.freeX() == 0 ? 0 : (double) left / s.freeX(), (double) bottom / s.lowest());
    }

    private static double clamp(double v) {
        return v >= 0 ? Math.min(v, 1) : 0; // NaN from a broken file ends up at 0
    }
}
