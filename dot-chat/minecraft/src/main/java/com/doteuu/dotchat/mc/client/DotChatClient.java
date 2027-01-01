package com.doteuu.dotchat.mc.client;

import com.doteuu.dotchat.logic.Classifier;
import com.doteuu.dotchat.logic.HintQueue;
import com.doteuu.dotchat.logic.Kind;
import com.doteuu.dotchat.logic.Motion;
import com.doteuu.dotchat.logic.Tab;
import com.doteuu.dotchat.logic.Tabs;
import com.doteuu.dotchat.mc.DotChat;
import com.doteuu.dotchat.mc.RawPayload;
import com.doteuu.dotchat.mixin.client.ChatComponentAccess;
import com.doteuu.dotchat.net.Payload;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/** The state of the client half. Everything here happens on the render thread. */
public final class DotChatClient {
    /** Room for a face in front of the text, in chat pixels. */
    private static final int FACE_ROOM = 10;

    private static ChatConfig config;
    private static boolean otherHeads;
    private static boolean otherAnimation;
    private static boolean otherHangul;

    private static final Tabs TABS = new Tabs();
    private static final HintQueue HINTS = new HintQueue();
    private static final Motion SLIDE = new Motion();
    private static ClientPacketListener connection;
    private static boolean saidHello;
    private static boolean serverAnswered;
    private static String shownFilter = "";

    private DotChatClient() {
    }

    public static void init() {
        // a mod that already does one of these things keeps doing it; Dot Chat leaves that part alone
        otherHeads = DotChat.platform().isModLoaded("chat_heads");
        otherAnimation = DotChat.platform().isModLoaded("chatanimation");
        otherHangul = DotChat.platform().isModLoaded("caramelchat");
        config = ChatConfig.load();
    }

    public static ChatConfig config() {
        return config;
    }

    public static Tabs tabs() {
        return TABS;
    }

    public static Motion slide() {
        return SLIDE;
    }

    public static boolean serverAnswered() {
        return serverAnswered;
    }

    public static boolean otherHeads() {
        return otherHeads;
    }

    public static boolean otherAnimation() {
        return otherAnimation;
    }

    public static boolean otherHangul() {
        return otherHangul;
    }

    public static boolean heads() {
        return config.heads && !otherHeads;
    }

    public static boolean animations() {
        return config.animations && !otherAnimation;
    }

    public static ChatConfig.Hangul hangul() {
        return otherHangul ? ChatConfig.Hangul.OFF : config.hangul;
    }

    public static int faceRoom() {
        return heads() ? FACE_ROOM : 0;
    }

    // ---- talking to the server ----

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientPacketListener now = mc.getConnection();
        if (now != connection) {
            connection = now;
            saidHello = false;
            serverAnswered = false;
            HINTS.clear();
        }
        // the server may name its channels a little after the player joined
        if (!saidHello && now != null && mc.player != null && DotChat.platform().canSendToServer()) {
            saidHello = true;
            DotChat.platform().sendToServer(new RawPayload(new Payload.Hello().encode()));
        }
    }

    public static void received(RawPayload raw) {
        Payload payload = Payload.decode(raw.bytes()).orElse(null);
        if (payload instanceof Payload.Hello) {
            serverAnswered = true;
        } else if (payload instanceof Payload.Hint hint) {
            HINTS.add(hint, Util.getMillis());
        }
    }

    // ---- messages ----

    /** Looks at a line that is about to go into the chat. */
    public static Lines.Info look(Component line) {
        long now = Util.getMillis();
        String text = line.getString();
        Payload.Hint hint = HINTS.take(text, now);
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            return new Lines.Info(Kind.NOTICE, null, now);
        }
        Origin origin = Origin.of(line);
        String key = line.getContents() instanceof TranslatableContents t ? t.getKey() : null;
        Classifier.Message message = origin == null
            ? new Classifier.Message(text, null, key, null, null)
            : new Classifier.Message(text, origin.chatType(), key, origin.sender(), origin.senderName());
        List<Classifier.Player> players = connection.getOnlinePlayers().stream().map(DotChatClient::player).toList();
        Classifier.Result result = Classifier.classify(message, hint, players);
        return new Lines.Info(result.kind(), skin(result.sender(), connection), now);
    }

    private static Classifier.Player player(PlayerInfo info) {
        Component shown = info.getTabListDisplayName();
        return new Classifier.Player(info.getProfile().getId(), info.getProfile().getName(),
            shown == null ? null : shown.getString());
    }

    private static Supplier<PlayerSkin> skin(UUID player, ClientPacketListener connection) {
        if (player == null) {
            return null;
        }
        PlayerInfo info = connection.getPlayerInfo(player);
        // kept as it is, so the face stays after the player left
        return info != null ? info::getSkin
            : Minecraft.getInstance().getSkinManager().lookupInsecure(new GameProfile(player, ""));
    }

    public static void arrived(Kind kind) {
        TABS.arrived(kind, chat().isChatFocused(), config.publicOnly);
    }

    /** Whether the message belongs on screen: a tab only hides something while the chat is open. */
    public static boolean shows(Kind kind) {
        return !config.tabs || !chat().isChatFocused() || TABS.current().shows(kind, config.publicOnly);
    }

    public static void select(Tab tab) {
        TABS.select(tab);
        refreshIfNeeded();
    }

    /** Builds the visible lines again when the chat was opened, closed or switched to another tab. */
    public static void refreshIfNeeded() {
        boolean open = chat().isChatFocused();
        String filter = open && config.tabs ? TABS.current() + (config.publicOnly ? " public" : "") : "";
        if (filter.equals(Tab.ALL.toString())) {
            filter = "";
        }
        if (open) {
            TABS.select(TABS.current());
        }
        if (!filter.equals(shownFilter)) {
            shownFilter = filter;
            refresh();
        }
    }

    public static void refresh() {
        chat().rescaleChat();
    }

    public static void forgetMessages() {
        TABS.clear();
        HINTS.clear();
    }

    static ChatComponent chat() {
        return Minecraft.getInstance().gui.getChat();
    }

    static int shownRows() {
        return Math.min(chat().getLinesPerPage(), ((ChatComponentAccess) chat()).dotchat$rows().size());
    }
}
