package com.doteuu.dotchat.mc.client;

import com.doteuu.dotchat.hangul.HangulComposer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/**
 * Writing Hangul in text fields. On Windows the letters come from the system's input method and only the unfinished one
 * is added here; with the built-in layout the keys themselves are turned into Hangul.
 */
public final class HangulInput {
    /** The Hangul/English key has no name of its own; these are its scancodes. */
    private static final int WINDOWS_HANGUL_SCANCODE = 0x1F2;
    private static final int LINUX_HANGUL_SCANCODE = 130;

    private static final HangulComposer COMPOSER = new HangulComposer();
    /** The field the open syllable belongs to. */
    private static EditBox owner;
    private static boolean builtInOn;
    private static WindowsIme windows;
    private static boolean lookedForWindows;

    private HangulInput() {
    }

    private static WindowsIme windows() {
        if (!lookedForWindows) {
            lookedForWindows = true;
            windows = WindowsIme.open();
        }
        return windows;
    }

    static boolean usesWindows() {
        return DotChatClient.hangul() == ChatConfig.Hangul.AUTO && windows() != null;
    }

    private static boolean usesBuiltIn() {
        return DotChatClient.hangul() == ChatConfig.Hangul.BUILT_IN
            || DotChatClient.hangul() == ChatConfig.Hangul.AUTO && windows() == null;
    }

    /** What to draw at the cursor of this field although it is not in its text yet. */
    public static String composing(EditBox box) {
        if (!box.canConsumeInput()) {
            return "";
        }
        if (usesWindows()) {
            return windows().composing();
        }
        return usesBuiltIn() && owner == box ? COMPOSER.preedit() : "";
    }

    /** True when the key became part of a syllable. */
    public static boolean charTyped(EditBox box, char key) {
        if (!usesBuiltIn() || !builtInOn || !box.canConsumeInput()) {
            return false;
        }
        if (!HangulComposer.handles(key)) {
            finish(box);
            return false;
        }
        if (owner != box) {
            drop();
            owner = box;
        }
        if (!box.getHighlighted().isEmpty()) {
            box.insertText("");
        }
        insert(box, COMPOSER.type(key));
        return true;
    }

    /** True when the key was for the syllable and the field should not see it. */
    public static boolean keyPressed(EditBox box, int key, int scancode) {
        if (!box.canConsumeInput()) {
            return false;
        }
        if (usesWindows()) {
            // while it composes, Windows keeps the keys to itself; this is only for those that come through anyway
            String open = isShift(key) ? "" : windows().composing();
            if (open.isEmpty()) {
                return false;
            }
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                return true;
            }
            if (!isPrintable(key)) {
                windows().cancel();
                box.insertText(open);
            }
            return false;
        }
        if (!usesBuiltIn()) {
            return false;
        }
        if (isToggle(key, scancode)) {
            finish(box);
            builtInOn = !builtInOn;
            return true;
        }
        if (owner != box || COMPOSER.isEmpty() || isShift(key)) {
            return false;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !Screen.hasControlDown()) {
            return COMPOSER.backspace();
        }
        if (!isPrintable(key) || Screen.hasControlDown()) {
            finish(box);
        }
        return false;
    }

    /** Puts the open syllable into the text, because the cursor is about to move or the field is left. */
    public static void finish(EditBox box) {
        if (owner == box) {
            insert(box, COMPOSER.flush());
        }
    }

    /** The text was replaced; the open syllable has nowhere to go. */
    public static void replaced(EditBox box) {
        if (owner == box) {
            drop();
        }
    }

    private static void drop() {
        COMPOSER.reset();
        owner = null;
    }

    private static void insert(EditBox box, String text) {
        if (!text.isEmpty()) {
            box.insertText(text);
        }
    }

    public static void screenChanged(Screen screen) {
        drop();
        if (DotChatClient.hangul() == ChatConfig.Hangul.OFF || windows() == null) {
            return;
        }
        windows().cancel();
        // without a screen there is nothing to write into, and the walking keys work in Hangul mode too
        windows().attach(screen != null && usesWindows());
    }

    /** Where the open letter is on screen, in GUI pixels. */
    public static void place(int x, int y) {
        if (usesWindows()) {
            double scale = Minecraft.getInstance().getWindow().getGuiScale();
            windows().place((int) (x * scale), (int) (y * scale));
        }
    }

    /** "한" or "A" for the corner of the chat line; null when it would mean nothing. */
    public static String mode() {
        if (usesWindows()) {
            return !windows().isKorean() ? null : windows().isHangul() ? "한" : "A";
        }
        return usesBuiltIn() ? builtInOn ? "한" : "A" : null;
    }

    private static boolean isToggle(int key, int scancode) {
        return key == GLFW.GLFW_KEY_RIGHT_ALT || scancode == WINDOWS_HANGUL_SCANCODE
            || Util.getPlatform() == Util.OS.LINUX && scancode == LINUX_HANGUL_SCANCODE;
    }

    private static boolean isShift(int key) {
        return key >= GLFW.GLFW_KEY_LEFT_SHIFT && key <= GLFW.GLFW_KEY_RIGHT_SUPER || key == GLFW.GLFW_KEY_CAPS_LOCK;
    }

    private static boolean isPrintable(int key) {
        return key >= GLFW.GLFW_KEY_SPACE && key <= GLFW.GLFW_KEY_GRAVE_ACCENT || key == GLFW.GLFW_KEY_UNKNOWN;
    }
}
