package com.doteuu.dotchat.dev;

import static com.doteuu.dotchat.dev.Game.MC;

import com.doteuu.dotchat.dev.mixin.AllMessages;
import com.doteuu.dotchat.logic.Kind;
import com.doteuu.dotchat.mc.client.DotChatClient;
import com.doteuu.dotchat.mc.client.Lines;
import java.net.InetAddress;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Two games and a proxy on this computer only: the guest joins the host's world through Velocity. The world acts like
 * a server whose chat plugin sends everything as system messages in a form nobody could guess.
 */
final class NetworkTest {
    private static final int WORLD_PORT = 25599;
    private static final int PROXY_PORT = 25598;

    private NetworkTest() {
    }

    static void host(Game game) throws Exception {
        ChatTest.newWorld(game);
        MinecraftServer server = MC.getSingleplayerServer();
        server.submit(() -> {
            server.setUsesAuthentication(false);
            // only games started from a build have this command, and Velocity does not know its arguments
            server.getCommands().getDispatcher().getRoot().getChildren().removeIf(c -> c.getName().equals("test"));
            try {
                server.getConnection().startTcpServerListener(InetAddress.getLoopbackAddress(), WORLD_PORT);
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        }).join();
        game.say("ok the world is open on this computer");
        game.until("the guest", 100, () -> server.getPlayerList().getPlayers().size() == 2);
        ServerPlayer guest = server.getPlayerList().getPlayerByName("Guest");
        game.check("the guest came in", true, guest != null);
        ScrambledChat.on = true;
        game.until("the guest to leave", 60, () -> server.getPlayerList().getPlayers().size() == 1);
        game.pause(300);
    }

    static void guest(Game game) throws Exception {
        long end = System.currentTimeMillis() + 90_000;
        while (MC.player == null) {
            if (System.currentTimeMillis() > end) {
                throw new IllegalStateException("could not join");
            }
            game.run(() -> ConnectScreen.startConnecting(new TitleScreen(), MC, new ServerAddress("127.0.0.1", PROXY_PORT),
                new ServerData("test", "127.0.0.1:" + PROXY_PORT, ServerData.Type.OTHER), false, null));
            for (int i = 0; i < 50 && MC.player == null; i++) {
                game.pause(100);
            }
        }
        game.pause(2000);
        game.check("the proxy answered", true, DotChatClient.serverAnswered());
        game.run(() -> MC.player.connection.sendChat("안녕 모두"));
        is(game, "✦ 손님 ✦ 안녕 모두", Kind.PUBLIC, true);
        game.run(() -> MC.player.connection.sendCommand("msg Tester 둘만의 이야기"));
        game.pause(800);
        GuiMessage last = ((AllMessages) MC.gui.getChat()).dotchat_dev$all().get(0);
        game.check("a real whisper", Kind.WHISPER, Lines.of(last).kind());
        game.run(() -> MC.player.connection.sendCommand("me 웃는다"));
        game.pause(500);
        game.openChat();
        game.pause(300);
        game.shot("guest");
        game.open(null);
        game.run(() -> MC.player.connection.getConnection().disconnect(Component.literal("done")));
        game.pause(500);
    }

    private static void is(Game game, String text, Kind kind, boolean face) throws Exception {
        game.pause(800);
        GuiMessage last = ((AllMessages) MC.gui.getChat()).dotchat_dev$all().get(0);
        game.check("the line", text, last.content().getString());
        game.check("its kind", kind, Lines.of(last).kind());
        game.check("its face", face, Lines.of(last).skin() != null);
    }
}
