package com.doteuu.testkit;

import com.doteuu.testkit.mixin.Farewell;
import com.doteuu.testkit.mixin.Titles;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Hands and eyes for test runs in real games. What was seen is left in {@code test/}: pictures and result.txt. */
public final class Game {
    public static final Minecraft MC = Minecraft.getInstance();
    private static final Logger LOG = LoggerFactory.getLogger("test");
    private final Path out;
    private final List<String> lines = new ArrayList<>();

    private Game() throws IOException {
        out = Files.createDirectories(Path.of("test"));
    }

    public interface Play {
        void with(Game game) throws Exception;
    }

    /** Plays on a thread of its own once the title screen is there, then closes the game. */
    public static void start(Play play) {
        Thread thread = new Thread(() -> {
            try {
                Game game = new Game();
                try {
                    game.until("the title screen", 120, () -> MC.screen != null && MC.getOverlay() == null);
                    play.with(game);
                } catch (Throwable e) {
                    LOG.error("test stopped", e);
                    game.say("STOPPED " + e);
                    game.signal("stopped");
                    game.shot("stopped");
                }
                long bad = game.lines.stream().filter(l -> !l.startsWith("ok ")).count();
                game.say(bad == 0 ? "all " + game.lines.size() + " checks passed" : bad + " of " + game.lines.size() + " checks FAILED");
            } catch (Exception e) {
                LOG.error("test could not finish", e);
            }
            MC.execute(MC::stop);
        }, "test");
        thread.setDaemon(true);
        thread.start();
    }

    // ---- notes ----

    public void say(String line) throws IOException {
        lines.add(line);
        LOG.info("TEST {}", line);
        Files.write(out.resolve("result.txt"), lines);
    }

    public void check(String what, Object expected, Object seen) throws IOException {
        say(expected.equals(seen) ? "ok " + what : "FAIL " + what + ": expected " + expected + ", saw " + seen);
    }

    public void until(String what, int seconds, BooleanSupplier done) throws InterruptedException {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (!done.getAsBoolean()) {
            if (System.currentTimeMillis() > end) {
                throw new IllegalStateException("waited too long for " + what);
            }
            Thread.sleep(50);
        }
    }

    public void pause(int ms) throws InterruptedException {
        Thread.sleep(ms);
    }

    /** Asks again when the game never got to it: leaving a server throws away all that still waits for the game's thread. */
    public <T> T client(Callable<T> what) {
        while (true) {
            AtomicBoolean taken = new AtomicBoolean();
            CompletableFuture<T> answer = MC.submit(() -> taken.compareAndSet(false, true) ? call(what) : null);
            try {
                return answer.get(3, TimeUnit.SECONDS);
            } catch (TimeoutException e) {
                if (!taken.compareAndSet(false, true)) {
                    return answer.join(); // it is being done right now, so it must not be done twice
                }
            } catch (ExecutionException e) {
                throw new CompletionException(e.getCause());
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    public <T> T server(Callable<T> what) {
        return MC.getSingleplayerServer().submit(() -> call(what)).join();
    }

    private static <T> T call(Callable<T> what) {
        try {
            return what.call();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public void run(Runnable what) {
        client(() -> {
            what.run();
            return null;
        });
    }

    public void shot(String name) {
        run(() -> {
            try (NativeImage image = Screenshot.takeScreenshot(MC.getMainRenderTarget())) {
                image.writeToFile(out.resolve(name + ".png"));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    /** Two games wait for each other through files next to their folders. */
    public void signal(String name) throws IOException {
        Files.writeString(Path.of("..", "signal-" + name), "");
    }

    public void await(String name, int seconds) throws InterruptedException {
        until("the signal " + name, seconds, () -> Files.exists(Path.of("..", "signal-" + name)) || Files.exists(Path.of("..", "signal-stopped")));
        if (!Files.exists(Path.of("..", "signal-" + name))) {
            throw new IllegalStateException("the other game stopped");
        }
    }

    // ---- worlds and servers, on this computer only ----

    public void newWorld(GameType type) throws InterruptedException {
        run(() -> {
            LevelSettings settings = new LevelSettings("test", type, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel("test-" + System.currentTimeMillis(), settings, new WorldOptions(1, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), null);
        });
        inWorld();
    }

    public void inWorld() throws InterruptedException {
        until("the world", 120, () -> MC.player != null && MC.screen == null && MC.getOverlay() == null);
        pause(1000);
    }

    /** Lets other games on this computer join the open world, without asking Mojang who they are. */
    public void open(int port) {
        server(() -> {
            MinecraftServer server = MC.getSingleplayerServer();
            server.setUsesAuthentication(false);
            server.getConnection().startTcpServerListener(InetAddress.getLoopbackAddress(), port);
            return null;
        });
    }

    public ServerPlayer player(String name) {
        return MC.getSingleplayerServer().getPlayerList().getPlayerByName(name);
    }

    /** Connects; true once in the world, false when turned away. */
    public boolean join(int port) throws InterruptedException {
        run(() -> ConnectScreen.startConnecting(new TitleScreen(), MC, new ServerAddress("127.0.0.1", port),
            new ServerData("test", "127.0.0.1:" + port, ServerData.Type.OTHER), false, null));
        until("an answer", 40, () -> MC.player != null && MC.screen == null || MC.screen instanceof DisconnectedScreen);
        return MC.player != null;
    }

    /** What the screen says after being turned away or sent out. */
    public String farewell() {
        return client(() -> MC.screen instanceof DisconnectedScreen s ? ((Farewell) s).testkit$details().reason().getString() : "no such screen: " + MC.screen);
    }

    /** The big words in the middle of the screen, with the smaller ones below. */
    public String title() {
        return client(() -> {
            Titles gui = (Titles) MC.gui;
            return gui.testkit$title() == null ? "" : gui.testkit$title().getString() + " / " + (gui.testkit$subtitle() == null ? "" : gui.testkit$subtitle().getString());
        });
    }

    public void open(Screen screen) throws InterruptedException {
        run(() -> MC.setScreen(screen));
        pause(300);
    }

    /** What the server list asks for, as it goes over the wire. */
    public static String ping(int port) throws IOException {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port)) {
            socket.setSoTimeout(5000);
            DataOutputStream to = new DataOutputStream(socket.getOutputStream());
            byte[] host = "127.0.0.1".getBytes(StandardCharsets.UTF_8);
            to.write(new byte[] {(byte) (host.length + 7), 0, (byte) 0xff, 5, (byte) host.length}); // packet 0, protocol 767
            to.write(host);
            to.writeShort(port);
            to.write(new byte[] {1, 1, 0});
            to.flush();
            DataInputStream from = new DataInputStream(socket.getInputStream());
            number(from);
            number(from);
            return new String(from.readNBytes(number(from)), StandardCharsets.UTF_8);
        }
    }

    private static int number(InputStream in) throws IOException {
        int value = 0;
        for (int shift = 0;; shift += 7) {
            int b = in.read();
            value |= (b & 0x7f) << shift;
            if (b < 0x80) {
                return value;
            }
        }
    }
}
