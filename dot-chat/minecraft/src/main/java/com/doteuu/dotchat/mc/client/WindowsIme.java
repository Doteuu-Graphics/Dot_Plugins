package com.doteuu.dotchat.mc.client;

import com.doteuu.dotchat.mc.DotChat;
import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.win32.StdCallLibrary;
import com.sun.jna.win32.W32APIOptions;
import java.nio.charset.StandardCharsets;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFWNativeWin32;
import org.lwjgl.system.windows.User32;
import org.lwjgl.system.windows.WindowProc;

/**
 * The input method of Windows, asked directly. The game's window library only hears about finished letters; this reads
 * the letter that is still being put together. All calls come from the thread that owns the window.
 */
final class WindowsIme {
    private interface Imm32 extends StdCallLibrary {
        Pointer ImmGetContext(Pointer window);

        boolean ImmReleaseContext(Pointer window, Pointer context);

        int ImmGetCompositionStringW(Pointer context, int index, Pointer buffer, int bytes);

        boolean ImmNotifyIME(Pointer context, int action, int index, int value);

        boolean ImmSetCandidateWindow(Pointer context, Pointer form);

        boolean ImmAssociateContextEx(Pointer window, Pointer context, int flags);

        boolean ImmGetOpenStatus(Pointer context);

        boolean ImmGetConversionStatus(Pointer context, Pointer conversion, Pointer sentence);
    }

    private interface Keyboard extends StdCallLibrary {
        Pointer GetKeyboardLayout(int thread);
    }

    private static final int GCS_COMPSTR = 0x0008;
    private static final int NI_COMPOSITIONSTR = 0x0015;
    private static final int CPS_CANCEL = 0x0004;
    private static final int CFS_CANDIDATEPOS = 0x0040;
    private static final int IACE_DEFAULT = 0x0010;
    private static final int IME_CMODE_NATIVE = 0x0001;
    private static final int LANG_KOREAN = 0x12;

    private static final int WM_IME_STARTCOMPOSITION = 0x010D;
    private static final int WM_IME_ENDCOMPOSITION = 0x010E;
    private static final int WM_IME_COMPOSITION = 0x010F;
    private static final int WM_IME_SETCONTEXT = 0x0281;
    private static final long GCS_RESULTSTR = 0x0800;
    private static final long ISC_SHOWUICOMPOSITIONWINDOW = 0x80000000L;

    private final Imm32 imm;
    private final Keyboard keyboard;
    /** Kept here because Windows holds on to its address as long as the window lives. */
    private WindowProc listener;
    private final Pointer window;
    private int candidateX = Integer.MIN_VALUE;
    private int candidateY;

    private WindowsIme(Imm32 imm, Keyboard keyboard, Pointer window) {
        this.imm = imm;
        this.keyboard = keyboard;
        this.window = window;
    }

    /** Null when this is not Windows or its input method cannot be reached. */
    static WindowsIme open() {
        if (Util.getPlatform() != Util.OS.WINDOWS) {
            return null;
        }
        try {
            long handle = GLFWNativeWin32.glfwGetWin32Window(Minecraft.getInstance().getWindow().getWindow());
            if (handle == 0) {
                return null;
            }
            WindowsIme ime = new WindowsIme(Native.load("imm32", Imm32.class, W32APIOptions.DEFAULT_OPTIONS),
                Native.load("user32", Keyboard.class, W32APIOptions.DEFAULT_OPTIONS), new Pointer(handle));
            ime.drawLettersOurselves();
            return ime;
        } catch (Throwable e) {
            DotChat.LOG.warn("The Windows input method is out of reach, using the built-in Hangul layout", e);
            return null;
        }
    }

    private interface Use<T> {
        T with(Pointer context);
    }

    private <T> T use(T without, Use<T> use) {
        Pointer context = imm.ImmGetContext(window);
        if (context == null) {
            return without;
        }
        try {
            return use.with(context);
        } finally {
            imm.ImmReleaseContext(window, context);
        }
    }

    /** What is being put together right now, or an empty string. */
    String composing() {
        return use("", context -> {
            int bytes = imm.ImmGetCompositionStringW(context, GCS_COMPSTR, null, 0);
            if (bytes <= 0) {
                return "";
            }
            Memory buffer = new Memory(bytes);
            int got = imm.ImmGetCompositionStringW(context, GCS_COMPSTR, buffer, bytes);
            return got <= 0 ? "" : new String(buffer.getByteArray(0, got), StandardCharsets.UTF_16LE);
        });
    }

    void cancel() {
        use(false, context -> imm.ImmNotifyIME(context, NI_COMPOSITIONSTR, CPS_CANCEL, 0));
    }

    /** Puts the list of candidates (Hanja) under the letter, in window pixels. */
    void place(int x, int y) {
        if (x == candidateX && y == candidateY) {
            return;
        }
        candidateX = x;
        candidateY = y;
        use(false, context -> {
            Memory candidates = new Memory(32); // index, style, point, rectangle
            candidates.clear();
            candidates.setInt(4, CFS_CANDIDATEPOS);
            candidates.setInt(8, x);
            candidates.setInt(12, y);
            return imm.ImmSetCandidateWindow(context, candidates);
        });
    }

    /** Takes the input method away from the window, or gives it back. Without it every key reaches the game. */
    void attach(boolean attach) {
        imm.ImmAssociateContextEx(window, null, attach ? IACE_DEFAULT : 0);
        candidateX = Integer.MIN_VALUE;
    }

    /**
     * Windows shows the unfinished letter in a little box of its own unless the window says that it draws the letter
     * itself, which it does by keeping these messages. Finished text is still passed on and arrives as usual.
     */
    private void drawLettersOurselves() {
        long handle = Pointer.nativeValue(window);
        long before = User32.GetWindowLongPtr(handle, User32.GWL_WNDPROC);
        listener = WindowProc.create((w, message, wParam, lParam) -> {
            if (message >= WM_IME_STARTCOMPOSITION && message <= WM_IME_COMPOSITION || message == WM_IME_SETCONTEXT) {
                if (HangulInput.usesWindows()) {
                    switch (message) {
                        case WM_IME_STARTCOMPOSITION, WM_IME_ENDCOMPOSITION -> {
                            return 0;
                        }
                        case WM_IME_COMPOSITION -> {
                            if ((lParam & GCS_RESULTSTR) == 0) {
                                return 0;
                            }
                            lParam &= GCS_RESULTSTR;
                        }
                        default -> lParam &= ~ISC_SHOWUICOMPOSITIONWINDOW;
                    }
                }
            }
            return User32.nCallWindowProc(before, w, message, wParam, lParam);
        });
        User32.SetWindowLongPtr(handle, User32.GWL_WNDPROC, listener.address());
    }

    boolean isKorean() {
        return (Pointer.nativeValue(keyboard.GetKeyboardLayout(0)) & 0x3FF) == LANG_KOREAN;
    }

    boolean isHangul() {
        return use(false, context -> {
            Memory modes = new Memory(8);
            return imm.ImmGetOpenStatus(context) && imm.ImmGetConversionStatus(context, modes, modes.share(4))
                && (modes.getInt(0) & IME_CMODE_NATIVE) != 0;
        });
    }
}
