package com.doteuu.dotchat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.doteuu.dotchat.logic.Kind;
import com.doteuu.dotchat.logic.Motion;
import com.doteuu.dotchat.logic.Placement;
import com.doteuu.dotchat.logic.Placement.Space;
import com.doteuu.dotchat.logic.Tab;
import com.doteuu.dotchat.logic.Tabs;
import org.junit.jupiter.api.Test;

class WindowTest {
    private static final Space SCREEN = new Space(640, 360, 330, 180, 27);

    @Test
    void goesWhereItIsPut() {
        Placement p = Placement.at(100, 250, SCREEN);
        assertEquals(100, p.left(SCREEN));
        assertEquals(250, p.bottom(SCREEN));
    }

    @Test
    void staysOnScreen() {
        Placement far = Placement.at(5000, 5000, SCREEN);
        assertEquals(310, far.left(SCREEN));
        assertEquals(333, far.bottom(SCREEN));
        Placement near = Placement.at(-50, -50, SCREEN);
        assertEquals(0, near.left(SCREEN));
        assertEquals(180, near.bottom(SCREEN));
        for (int w = 100; w <= 2000; w += 50) {
            for (int h = 60; h <= 1200; h += 50) {
                Space s = new Space(w, h, 330, 180, 27);
                for (Placement p : new Placement[] {far, near, Placement.at(100, 250, SCREEN)}) {
                    assertTrue(p.left(s) >= 0 && (p.left(s) + 330 <= w || p.left(s) == 0), w + "x" + h);
                    assertTrue(p.bottom(s) <= h - 27, w + "x" + h);
                }
            }
        }
    }

    @Test
    void keepsItsCornerAfterAResize() {
        Space big = new Space(1280, 720, 330, 180, 27);
        Placement corner = Placement.at(310, 180, SCREEN);
        assertEquals(1280 - 330, corner.left(big));
        Placement low = Placement.at(0, 333, SCREEN);
        assertEquals(720 - 27, low.bottom(big));
    }

    @Test
    void movesDownWhenItFillsNearTheTop() {
        Space oneRow = new Space(640, 360, 330, 9, 27);
        Placement top = Placement.at(0, 9, oneRow);
        assertEquals(9, top.bottom(oneRow));
        assertEquals(90, top.bottom(new Space(640, 360, 330, 90, 27)));
    }

    @Test
    void readsBrokenNumbers() {
        assertEquals(new Placement(0, 1), new Placement(Double.NaN, 7));
    }

    @Test
    void countsWhatWasNotSeen() {
        Tabs tabs = new Tabs();
        tabs.arrived(Kind.PUBLIC, false, false);
        tabs.arrived(Kind.WHISPER, false, false);
        tabs.arrived(Kind.NOTICE, true, false);
        assertEquals(0, tabs.unread(Tab.ALL));
        assertEquals(1, tabs.unread(Tab.WHISPER));
        assertEquals(1, tabs.unread(Tab.NOTICE));

        tabs.select(Tab.WHISPER);
        assertEquals(0, tabs.unread(Tab.WHISPER));
        tabs.arrived(Kind.WHISPER, true, false);
        assertEquals(0, tabs.unread(Tab.WHISPER));
        assertEquals(0, tabs.unread(Tab.ALL), "it was on screen");
        tabs.arrived(Kind.PUBLIC, true, false);
        assertEquals(1, tabs.unread(Tab.ALL));
    }

    @Test
    void theFirstTabCanBePublicOnly() {
        assertTrue(Tab.ALL.shows(Kind.NOTICE, false));
        assertEquals(false, Tab.ALL.shows(Kind.NOTICE, true));
        assertEquals(true, Tab.ALL.shows(Kind.PUBLIC, true));
    }

    @Test
    void slidesIntoPlace() {
        Motion motion = new Motion();
        motion.push(9, 27, 0);
        assertEquals(9, motion.offset(0));
        assertTrue(motion.offset(50) < 9 && motion.offset(50) > motion.offset(100));
        assertEquals(0, motion.offset(1000));
        for (int i = 0; i < 20; i++) {
            motion.push(9, 27, 1000 + i);
        }
        assertTrue(motion.offset(1020) <= 27);
        assertEquals(0, Motion.ease(0, 100));
        assertEquals(1, Motion.ease(500, 100));
    }
}
