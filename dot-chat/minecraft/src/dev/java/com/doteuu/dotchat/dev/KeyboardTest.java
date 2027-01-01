package com.doteuu.dotchat.dev;

import static com.doteuu.dotchat.dev.Game.MC;

import com.doteuu.dotchat.mc.client.ChatConfig;
import com.doteuu.dotchat.mc.client.DotChatClient;
import com.doteuu.dotchat.mc.client.HangulInput;
import com.doteuu.dotchat.dev.mixin.AllMessages;
import com.sun.jna.Memory;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWin32;

/**
 * Types with real key presses through the Korean input method of Windows. Every press is checked first to go to the
 * game's own window; when somebody clicks elsewhere the test stops.
 */
final class KeyboardTest {
    private static final NativeLibrary USER = NativeLibrary.getInstance("user32");
    private static final NativeLibrary IMM = NativeLibrary.getInstance("imm32");

    private final Game game;
    private final Pointer window = new Pointer(GLFWNativeWin32.glfwGetWin32Window(MC.getWindow().getWindow()));

    private KeyboardTest(Game game) {
        this.game = game;
    }

    static void play(Game game) throws Exception {
        new KeyboardTest(game).play();
    }

    private void play() throws Exception {
        DotChatClient.config().hangul = ChatConfig.Hangul.AUTO;
        ChatTest.newWorld(game);
        game.run(() -> GLFW.glfwFocusWindow(MC.getWindow().getWindow()));
        game.pause(500);
        if (!inFront()) {
            throw new IllegalStateException("the game window is not in front, so no key was pressed");
        }
        game.openChat();
        game.check("a Korean keyboard is there", true, game.client(this::korean));
        game.check("the corner shows Hangul", "한", game.client(HangulInput::mode));
        press(0x20, 0x25, 0x1F, 0x1F, 0x16, 0x20); // d k s s u d
        game.check("the finished syllable is in the field", "안", game.client(() -> field().getValue()));
        game.check("the open one is shown", "녕", game.client(() -> HangulInput.composing(field())));
        picture();
        press(0x0E);
        game.check("Backspace takes back one letter", "녀", game.client(() -> HangulInput.composing(field())));
        press(0x20);
        press(0x1C);
        game.pause(500);
        game.check("Enter sends all of it", "<Tester> 안녕",
            ((AllMessages) MC.gui.getChat()).dotchat_dev$all().get(0).content().getString());
        game.check("and closes the chat", true, MC.screen == null);

        key(0x11, true);
        game.pause(250);
        game.check("walking works in Hangul mode", true, MC.options.keyUp.isDown());
        key(0x11, false);
        press(0x14);
        game.pause(300);
        game.check("T opens the chat in Hangul mode", true, MC.screen instanceof ChatScreen);
        game.check("without leaving a letter behind", "", game.client(() -> field().getValue() + HangulInput.composing(field())));
        press(0x22, 0x25, 0x01); // g k Escape: the first one may only end the composition
        game.pause(200);
        if (MC.screen instanceof ChatScreen) {
            press(0x01);
            game.pause(200);
        }
        game.check("Escape closes the chat", true, MC.screen == null);
        press(0x14);
        game.pause(300);
        game.check("nothing is left over after Escape", "", game.client(() -> HangulInput.composing(field())));
        game.open(null);
    }

    private static EditBox field() {
        return (EditBox) MC.screen.getFocused();
    }

    private boolean inFront() {
        return window.equals(USER.getFunction("GetForegroundWindow").invokePointer(new Object[0]));
    }

    private boolean korean() {
        Memory layouts = new Memory(8 * 16);
        int count = USER.getFunction("GetKeyboardLayoutList").invokeInt(new Object[] {16, layouts});
        for (int i = 0; i < count; i++) {
            long layout = layouts.getLong(8L * i);
            if ((layout & 0x3FF) == 0x12) {
                USER.getFunction("ActivateKeyboardLayout").invokePointer(new Object[] {new Pointer(layout), 0});
                Pointer context = IMM.getFunction("ImmGetContext").invokePointer(new Object[] {window});
                IMM.getFunction("ImmSetOpenStatus").invokeInt(new Object[] {context, 1});
                IMM.getFunction("ImmSetConversionStatus").invokeInt(new Object[] {context, 1, 0});
                IMM.getFunction("ImmReleaseContext").invokeInt(new Object[] {window, context});
                return true;
            }
        }
        return false;
    }

    private void press(int... scancodes) throws Exception {
        for (int code : scancodes) {
            key(code, true);
            game.pause(30);
            key(code, false);
            game.pause(60);
        }
        game.pause(120);
    }

    private void key(int scancode, boolean down) {
        if (!inFront()) {
            throw new IllegalStateException("another window came to the front, so the rest was not typed");
        }
        Memory input = new Memory(40); // INPUT: a keyboard event given by its scancode
        input.clear();
        input.setInt(0, 1);
        input.setShort(10, (short) scancode);
        input.setInt(12, 0x0008 | (down ? 0 : 0x0002));
        USER.getFunction("SendInput").invokeInt(new Object[] {1, input, 40});
    }

    /** Asks the script that started the test for a picture from outside: Windows' own box would not be in the game's. */
    private void picture() throws Exception {
        game.shot("composing");
        int[] x = new int[1];
        int[] y = new int[1];
        game.run(() -> GLFW.glfwGetWindowPos(MC.getWindow().getWindow(), x, y));
        Files.writeString(Path.of("chat-test", "picture.txt"),
            x[0] + " " + y[0] + " " + (x[0] + MC.getWindow().getScreenWidth()) + " " + (y[0] + MC.getWindow().getScreenHeight()));
        game.pause(1200);
    }
}
