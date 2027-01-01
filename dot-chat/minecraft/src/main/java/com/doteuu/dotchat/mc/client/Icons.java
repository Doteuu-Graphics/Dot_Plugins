package com.doteuu.dotchat.mc.client;

import net.minecraft.client.gui.GuiGraphics;

/** Small pictures drawn pixel by pixel, so they fit Minecraft's font at any scale. */
enum Icons {
    NOTICE(
        "......#.",
        "....###.",
        "#######.",
        "#######.",
        "#######.",
        "....###.",
        ".##...#.",
        ".##....."),
    WHISPER(
        "........",
        "#######.",
        "##...##.",
        "#.#.#.#.",
        "#..#..#.",
        "#.....#.",
        "#######.",
        "........"),
    MOVE(
        "...#....",
        "..###...",
        ".#.#.#..",
        "#######.",
        ".#.#.#..",
        "..###...",
        "...#....",
        "........"),
    SETTINGS(
        "..#.#...",
        ".#####..",
        "##...##.",
        ".#...#..",
        "##...##.",
        ".#####..",
        "..#.#...",
        "........"),
    RESET(
        "..###.#.",
        ".#...##.",
        "#...###.",
        "#.......",
        "#.....#.",
        ".#...#..",
        "..###...",
        "........");

    private final String[] rows;

    Icons(String... rows) {
        this.rows = rows;
    }

    void draw(GuiGraphics g, int x, int y, int color) {
        for (int row = 0; row < rows.length; row++) {
            String dots = rows[row];
            for (int from = dots.indexOf('#'); from >= 0; ) {
                int to = from;
                while (to < dots.length() && dots.charAt(to) == '#') {
                    to++;
                }
                g.fill(x + from, y + row, x + to, y + row + 1, color);
                from = dots.indexOf('#', to);
            }
        }
    }
}
