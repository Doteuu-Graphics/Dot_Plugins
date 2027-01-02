package com.doteuu.dotchat.dev;

import static com.doteuu.dotchat.dev.Game.MC;

import com.doteuu.dotchat.dev.mixin.AllMessages;
import com.doteuu.dotchat.dev.mixin.PlayerNames;
import com.doteuu.dotchat.logic.Kind;
import com.doteuu.dotchat.logic.Tab;
import com.doteuu.dotchat.mc.client.ChatConfig;
import com.doteuu.dotchat.mc.client.ChatWindow;
import com.doteuu.dotchat.mc.client.DotChatClient;
import com.doteuu.dotchat.mc.client.HangulInput;
import com.doteuu.dotchat.mc.client.Lines;
import com.doteuu.dotchat.mc.client.SettingsScreen;
import com.doteuu.dotchat.mixin.client.ChatComponentAccess;
import com.mojang.authlib.GameProfile;
import com.sun.jna.Function;
import com.sun.jna.Memory;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Pointer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWNativeWin32;

/** Uses the chat in a fresh single-player world. What it saw is left in {@code chat-test/} in the run folder. */
final class ChatTest {
    private final Game game;

    private ChatTest(Game game) {
        this.game = game;
    }

    static void play(Game game) throws Exception {
        new ChatTest(game).play();
    }

    private void play() throws Exception {
        newWorld(game);
        ChatConfig config = DotChatClient.config();
        config.hangul = ChatConfig.Hangul.BUILT_IN;
        config.place(null);
        config.publicOnly = false;
        game.run(DotChatClient::refresh);
        game.until("the answer of the server", 10, DotChatClient::serverAnswered);
        game.check("the server half answered", true, DotChatClient.serverAnswered());

        somePlayers();
        if (DotChatClient.otherHangul()) {
            others();
        } else {
            hangul();
        }
        messages();
        tabs();
        moving();
        game.open(new SettingsScreen(null));
        game.shot("settings");
        game.open(null);
        if (!DotChatClient.otherHangul()) {
            windowsInput();
        }
    }

    static void newWorld(Game game) throws Exception {
        game.run(() -> {
            LevelSettings settings = new LevelSettings("chat test", GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel("chat-test-" + System.currentTimeMillis(), settings,
                new WorldOptions(1, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                    .value().createWorldDimensions(), null);
        });
        game.until("the world", 120, () -> MC.player != null && MC.screen == null && MC.getOverlay() == null);
        game.pause(1500);
    }

    private ServerPlayer host() {
        return MC.getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    /** Names for the player list, so that there are faces to show. */
    private void somePlayers() {
        game.run(() -> {
            for (String name : List.of("Alex", "Minji", "Steve")) {
                UUID id = UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
                ((PlayerNames) MC.getConnection()).dotchat_dev$all().put(id, new PlayerInfo(new GameProfile(id, name), false));
            }
        });
    }

    private EditBox field() {
        return (EditBox) MC.screen.getFocused();
    }

    private void hangul() throws Exception {
        game.openChat();
        game.key(GLFW.GLFW_KEY_RIGHT_ALT);
        game.type("dkssudgktpdy ehxm cotdl");
        game.type("qslek");
        game.check("the open syllable is shown, not written", "다", game.client(() -> HangulInput.composing(field())));
        game.check("the finished ones are in the field", "안녕하세요 도트 챗입니", game.client(() -> field().getValue()));
        game.key(GLFW.GLFW_KEY_BACKSPACE);
        game.key(GLFW.GLFW_KEY_BACKSPACE);
        game.key(GLFW.GLFW_KEY_BACKSPACE);
        game.key(GLFW.GLFW_KEY_BACKSPACE);
        game.type("dlqslek");
        game.pause(100);
        game.shot("hangul-composing");
        // in the middle of the text as well
        game.key(GLFW.GLFW_KEY_HOME);
        game.check("moving the cursor closes the syllable", "", game.client(() -> HangulInput.composing(field())));
        game.type("gks");
        game.pause(100);
        game.shot("hangul-at-the-start");
        game.key(GLFW.GLFW_KEY_BACKSPACE);
        game.key(GLFW.GLFW_KEY_BACKSPACE);
        game.key(GLFW.GLFW_KEY_BACKSPACE);
        game.key(GLFW.GLFW_KEY_END);
        game.type("gk");
        String written = game.client(() -> field().getValue());
        game.key(GLFW.GLFW_KEY_ENTER);
        game.pause(500);
        game.check("Enter sends the open syllable too", "<Tester> " + written + "하", newest().content().getString());
        game.check("my message is chat", Kind.PUBLIC, Lines.of(newest()).kind());
        game.check("with my face", true, Lines.of(newest()).skin() != null);
        game.openChat();
        game.key(GLFW.GLFW_KEY_RIGHT_ALT);
        game.type("/time set noon");
        game.check("back to Latin letters", "/time set noon", game.client(() -> field().getValue()));
        game.key(GLFW.GLFW_KEY_ENTER);
        game.pause(300);
        game.check("command output is a notice", Kind.NOTICE, Lines.of(newest()).kind());
    }

    /** caramelChat, Chat Heads and Chat Animation are installed too: each keeps doing what it does. */
    private void others() throws Exception {
        game.check("faces are left to Chat Heads", false, DotChatClient.heads());
        game.check("animation is left to Chat Animation", false, DotChatClient.animations());
        game.check("Hangul is left to caramelChat", ChatConfig.Hangul.OFF, DotChatClient.hangul());
        game.openChat();
        game.type("hello");
        game.check("typing still works", "hello", game.client(() -> field().getValue()));
        game.key(GLFW.GLFW_KEY_ENTER);
        game.pause(500);
        game.check("and sends", "<Tester> hello", newest().content().getString());
        command("time set noon");
    }

    private static GuiMessage newest() {
        // the newest message that made it into the list, whatever tab is open
        return ((AllMessages) MC.gui.getChat()).dotchat_dev$all().get(0);
    }

    private void system(String text) throws Exception {
        MC.getSingleplayerServer().submit(() -> host().sendSystemMessage(Component.literal(text))).join();
        game.pause(120);
    }

    private void is(String text, Kind kind, boolean face) throws Exception {
        game.check("\"" + text + "\" arrived", true, newest().content().getString().contains(text));
        game.check("\"" + text + "\" is " + kind, kind, Lines.of(newest()).kind());
        game.check("\"" + text + "\" face", face, Lines.of(newest()).skin() != null);
    }

    private void command(String line) throws Exception {
        game.run(() -> MC.player.connection.sendCommand(line));
        game.pause(250);
    }

    private void messages() throws Exception {
        system("[VIP] Alex: 오늘 저녁에 같이 할 사람?");
        is("같이 할 사람", Kind.PUBLIC, true);
        system("§b민지§f님이 서버에 접속했습니다");
        is("접속했습니다", Kind.NOTICE, false);
        system("[Minji -> me] 비밀 이야기야");
        is("비밀 이야기야", Kind.WHISPER, true);
        MC.getSingleplayerServer().submit(() -> {
            ChatType.Bound type = ChatType.bind(ChatType.CHAT, host().server.registryAccess(), Component.literal("Steve"));
            host().connection.sendDisguisedChatMessage(Component.literal(
                "이 메시지는 아주 길어서 채팅창 너비를 넘고 다음 줄로 이어지는데, 이어지는 줄도 얼굴 옆에 가지런히 놓여야 합니다."), type);
        }).join();
        game.pause(250);
        is("가지런히", Kind.PUBLIC, true);
        command("msg Tester 나에게 쓰는 귓속말");
        is("나에게 쓰는 귓속말", Kind.WHISPER, true);
        command("say 10분 뒤에 서버를 다시 켭니다");
        is("서버를 다시 켭니다", Kind.NOTICE, true);

        // what the server says about a line beats how it looks
        String looksLikeChat = "[방송] Alex: 이벤트 시작";
        MC.getSingleplayerServer().submit(() -> {
            com.doteuu.dotchat.mc.DotChat.command(host(), "공지 이벤트 시작");
            host().sendSystemMessage(Component.literal(looksLikeChat));
        }).join();
        game.pause(200);
        is("이벤트 시작", Kind.NOTICE, true);

        game.pause(400);
        game.shot("closed");
        MC.getSingleplayerServer().submit(() -> host().sendSystemMessage(Component.literal("Alex: 스르륵"))).join();
        long end = System.currentTimeMillis() + 400;
        double most = 0;
        for (int i = 0; System.currentTimeMillis() < end; i++) {
            most = Math.max(most, game.client(() -> DotChatClient.slide().offset(Util.getMillis())));
            if (i == 1 || i == 3) {
                game.shot("sliding-" + i);
            }
        }
        game.check("a new message slides in", DotChatClient.animations(), most > 1);
        game.check("and comes to rest", 0.0, game.client(() -> DotChatClient.slide().offset(Util.getMillis())));
    }

    private int rows() {
        return ((ChatComponentAccess) MC.gui.getChat()).dotchat$rows().size();
    }

    private void tabs() throws Exception {
        game.openChat();
        int all = rows();
        game.check("whispers nobody opened yet", 3, DotChatClient.tabs().unread(Tab.WHISPER));
        game.shot("tab-all");
        int y = ChatWindow.bottom() + 6;
        game.click(55, y);
        game.check("clicking opens the whisper tab", Tab.WHISPER, DotChatClient.tabs().current());
        game.check("only whispers are left", 3, rows());
        game.check("and they are read", 0, DotChatClient.tabs().unread(Tab.WHISPER));
        system("Alex: 다른 탭에 온 말");
        game.check("chat elsewhere is counted", 1, DotChatClient.tabs().unread(Tab.ALL));
        game.pause(200);
        game.shot("tab-whisper");
        game.run(() -> DotChatClient.select(Tab.NOTICE));
        game.pause(200);
        game.shot("tab-notice");
        game.open(null);
        game.pause(100);
        game.check("everything is back when the chat is closed", all + 1, rows());
        game.run(() -> DotChatClient.select(Tab.ALL));
    }

    private void moving() throws Exception {
        game.openChat();
        game.check("starts where Minecraft puts it", 0, ChatWindow.shiftX() + ChatWindow.shiftY());
        int width = MC.getWindow().getGuiScaledWidth();
        int y = ChatWindow.bottom() - 4;
        game.move(200, y);
        game.pause(60);
        game.move(200, y);
        game.button(true);
        for (int i = 1; i <= 10; i++) {
            game.move(200 + 12 * i, y - 6 * i);
            game.pause(30);
        }
        game.shot("dragging");
        game.button(false);
        game.pause(100);
        game.check("moved with the mouse to the right", 120, ChatWindow.shiftX());
        game.check("and up", -60, ChatWindow.shiftY());

        // the handle, far over the corner
        int handleY = ChatWindow.bottom() + 6;
        game.move(125, handleY);
        game.pause(60);
        game.move(125, handleY);
        game.button(true);
        game.move(width + 500, -500);
        game.pause(100);
        game.button(false);
        game.pause(100);
        game.check("stays on screen", true, ChatWindow.shiftX() < width - 100 && ChatWindow.bottom() > 100);
        game.shot("top-right");

        game.run(() -> MC.getWindow().setWindowed(900, 620));
        game.pause(700);
        int w = MC.getWindow().getGuiScaledWidth();
        game.check("still on screen in a smaller window", true, ChatWindow.shiftX() >= 0 && ChatWindow.shiftX() < w - 100
            && ChatWindow.bottom() < MC.getWindow().getGuiScaledHeight());
        game.shot("smaller-window");
        game.open(null);
        game.shot("smaller-window-closed");
        game.run(() -> MC.getWindow().setWindowed(1280, 720));
        game.pause(700);

        // a link in a moved window is still where it looks like it is
        system("x");
        MC.getSingleplayerServer().submit(() -> host().server.getCommands().performPrefixedCommand(
            host().createCommandSourceStack(), "tellraw @s {\"text\":\"누르면 입력\",\"clickEvent\":{\"action\":\"suggest_command\",\"value\":\"눌렀다\"}}")).join();
        game.openChat();
        game.click(ChatWindow.shiftX() + 20, ChatWindow.bottom() - 4);
        game.check("clicking text in the moved window", "눌렀다", game.client(() -> field().getValue()));
        ChatConfig config = DotChatClient.config();
        game.check("the place is remembered", true, config.placement() != null);
        game.run(ChatWindow::reset);
        game.check("and can be reset", 0, ChatWindow.shiftX() + ChatWindow.shiftY());
        game.open(null);
    }

    /** Gives the input method of Windows something to compose, without touching the keyboard of whoever sits here. */
    private void windowsInput() throws Exception {
        if (Util.getPlatform() != Util.OS.WINDOWS) {
            return;
        }
        DotChatClient.config().hangul = ChatConfig.Hangul.AUTO;
        game.openChat();
        NativeLibrary imm = NativeLibrary.getInstance("imm32");
        Pointer window = new Pointer(GLFWNativeWin32.glfwGetWin32Window(MC.getWindow().getWindow()));
        Function get = imm.getFunction("ImmGetContext");
        Function set = imm.getFunction("ImmSetCompositionStringW");
        Function release = imm.getFunction("ImmReleaseContext");
        game.type("abc");
        boolean done = game.client(() -> {
            Pointer context = get.invokePointer(new Object[] {window});
            byte[] text = "한".getBytes(StandardCharsets.UTF_16LE);
            Memory buffer = new Memory(text.length);
            buffer.write(0, text, 0, text.length);
            int ok = set.invokeInt(new Object[] {context, 9, buffer, text.length, null, 0});
            release.invokeInt(new Object[] {window, context});
            return ok != 0;
        });
        game.pause(200);
        game.say((done ? "ok" : "FAIL") + " Windows took a letter to compose");
        game.check("the letter Windows is composing is shown", "한", game.client(() -> HangulInput.composing(field())));
        game.shot("windows-composing");
        game.key(GLFW.GLFW_KEY_LEFT);
        game.check("leaving it writes it", "abc한", game.client(() -> field().getValue()));
        game.open(null);
        game.check("while playing the game gets every key", true, game.client(() -> {
            Pointer context = get.invokePointer(new Object[] {window});
            if (context != null) {
                release.invokeInt(new Object[] {window, context});
            }
            return context == null;
        }));
        game.openChat();
        game.check("and the input method is back for the chat", true, game.client(() -> {
            Pointer context = get.invokePointer(new Object[] {window});
            if (context != null) {
                release.invokeInt(new Object[] {window, context});
            }
            return context != null;
        }));
        game.open(null);
    }
}
