package com.doteuu.dotchat.dev;

import com.doteuu.dotchat.mc.DotChat;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;

/** Hands and eyes for the test runs: acts like a player, looks at the game and writes down what it saw. */
final class Game {
    static final Minecraft MC = Minecraft.getInstance();
    private final Path out;
    private final List<String> lines = new ArrayList<>();

    Game(String folder) throws IOException {
        out = Files.createDirectories(Path.of(folder));
    }

    interface Play {
        void with(Game game) throws Exception;
    }

    /** Plays on a thread of its own once the title screen is there, then closes the game. */
    static void start(String folder, Play play) {
        Thread thread = new Thread(() -> {
            try {
                Game game = new Game(folder);
                try {
                    game.until("the title screen", 120, () -> MC.screen != null && MC.getOverlay() == null);
                    play.with(game);
                } catch (Throwable e) {
                    DotChat.LOG.error("test stopped", e);
                    game.say("STOPPED " + e);
                    game.shot("stopped");
                }
                long bad = game.lines.stream().filter(l -> !l.startsWith("ok ")).count();
                game.say(bad == 0 ? "all " + game.lines.size() + " checks passed" : bad + " of " + game.lines.size() + " checks FAILED");
            } catch (Exception e) {
                DotChat.LOG.error("test could not finish", e);
            }
            MC.execute(MC::stop);
        }, "chat test");
        thread.setDaemon(true);
        thread.start();
    }

    void say(String line) throws IOException {
        lines.add(line);
        DotChat.LOG.info("TEST {}", line);
        Files.write(out.resolve("result.txt"), lines);
    }

    void check(String what, Object expected, Object seen) throws IOException {
        say(expected.equals(seen) ? "ok " + what : "FAIL " + what + ": expected " + expected + ", saw " + seen);
    }

    void until(String what, int seconds, BooleanSupplier done) throws InterruptedException {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (!done.getAsBoolean()) {
            if (System.currentTimeMillis() > end) {
                throw new IllegalStateException("waited too long for " + what);
            }
            Thread.sleep(50);
        }
    }

    <T> T client(Callable<T> what) {
        return MC.submit(() -> {
            try {
                return what.call();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }).join();
    }

    void run(Runnable what) {
        MC.submit(what).join();
    }

    void pause(int ms) throws InterruptedException {
        Thread.sleep(ms);
    }

    void shot(String name) {
        run(() -> {
            try (NativeImage image = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
                image.writeToFile(out.resolve(name + ".png"));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    void open(Screen screen) throws InterruptedException {
        run(() -> MC.setScreen(screen));
        pause(300);
    }

    void openChat() throws InterruptedException {
        open(new ChatScreen(""));
    }

    /** Presses a key and types the letter that comes with it, in the order the window library reports them. */
    void type(String keys) {
        for (char c : keys.toCharArray()) {
            run(() -> {
                MC.screen.keyPressed(c == ' ' ? 32 : Character.toUpperCase(c), 0, 0);
                if (MC.screen != null) {
                    MC.screen.charTyped(c, 0);
                }
            });
        }
    }

    void key(int key) {
        run(() -> MC.screen.keyPressed(key, 0, 0));
    }

    // the mouse goes through the same methods a real one does; positions are GUI pixels

    void move(double x, double y) {
        double scale = MC.getWindow().getGuiScale();
        run(() -> mouse("onMove", new Class<?>[] {long.class, double.class, double.class},
            MC.getWindow().getWindow(), x * scale, y * scale));
    }

    void button(boolean down) {
        run(() -> mouse("onPress", new Class<?>[] {long.class, int.class, int.class, int.class},
            MC.getWindow().getWindow(), 0, down ? 1 : 0, 0));
    }

    void click(double x, double y) throws InterruptedException {
        move(x, y);
        pause(50);
        move(x, y);
        button(true);
        pause(50);
        button(false);
        pause(150);
    }

    private static void mouse(String method, Class<?>[] types, Object... args) {
        try {
            var m = MouseHandler.class.getDeclaredMethod(method, types);
            m.setAccessible(true);
            m.invoke(MC.mouseHandler, args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
