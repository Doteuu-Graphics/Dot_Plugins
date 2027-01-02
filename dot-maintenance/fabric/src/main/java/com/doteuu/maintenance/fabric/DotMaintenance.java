package com.doteuu.maintenance.fabric;

import com.doteuu.maintenance.logic.Event;
import com.doteuu.maintenance.logic.Kind;
import com.doteuu.maintenance.logic.Maintenance;
import com.doteuu.maintenance.logic.Texts;
import com.doteuu.maintenance.logic.Window;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DotMaintenance implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Dot Maintenance");
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final Duration TELL_NEWCOMERS = Duration.ofHours(1);
    static final Texts TEXTS = new Texts(ZoneId.systemDefault());
    /** Of the running server; null while none runs. Read by the network threads too. */
    private static volatile Maintenance current;

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            FabricLoader loader = FabricLoader.getInstance();
            Path game = loader.getGameDir();
            String version = loader.getModContainer("dot_maintenance").orElseThrow().getMetadata().getVersion().getFriendlyString().split("\\+")[0];
            current = new Maintenance(game.resolve("dot"), loader.getConfigDir().resolve("dot-maintenance/commands.json"), version, LOG);
            tick(server);
        });
        ServerTickEvents.END_SERVER_TICK.register(DotMaintenance::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> current = null);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> greet(handler.player));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> Commands.register(dispatcher));
    }

    static Maintenance current() {
        return current;
    }

    /** Why this player cannot come in, or null. */
    public static Component refusal(MinecraftServer server, GameProfile profile) {
        Maintenance m = current;
        Window w = m == null ? null : m.active();
        return w == null || mayStay(m, server, profile) ? null : closed(w);
    }

    /** The answer for the server list with the maintenance in it, or null when there is nothing to add. */
    public static <T> String describe(Codec<T> codec, T status) {
        Maintenance m = current;
        if (m == null || m.active() == null && m.next() == null) {
            return null;
        }
        JsonElement answer = codec.encodeStart(JsonOps.INSTANCE, status).result().orElse(null);
        return answer != null && answer.isJsonObject() && m.describe(answer.getAsJsonObject(), Instant.now(), TEXTS) ? GSON.toJson(answer) : null;
    }

    private static boolean mayStay(Maintenance m, MinecraftServer server, GameProfile profile) {
        return server.isSingleplayerOwner(profile) || m.mayStay(profile.getName(), server.getPlayerList().isOp(profile));
    }

    private static void tick(MinecraftServer server) {
        Maintenance m = current;
        if (m == null) {
            return;
        }
        Instant now = Instant.now();
        for (Event event : m.tick(now)) {
            tell(server, m, event, now);
        }
        // not only when it begins: somebody may have been on the way in, or lose the right to stay
        Window w = m.active();
        if (w != null) {
            for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
                if (!mayStay(m, server, player.getGameProfile())) {
                    player.connection.disconnect(closed(w));
                }
            }
        }
    }

    private static void tell(MinecraftServer server, Maintenance m, Event event, Instant now) {
        Window w = event.window();
        String name = w.kind().label;
        if (event instanceof Event.Warning warning) {
            int safe = m.safePlace();
            boolean counting = Texts.counting(warning.seconds());
            title(server, paint(w, TEXTS.title(warning)), TEXTS.subtitle(warning, safe), counting);
            if (!counting) {
                chat(server, w, TEXTS.chat(warning, now, safe));
            }
        } else if (event instanceof Event.Began) {
            LOG.info("maintenance {} began", w.id());
            // only those who may stay are still there to read it
            server.getPlayerList().getPlayers().stream().filter(p -> mayStay(m, server, p.getGameProfile())).forEach(p -> p.sendSystemMessage(
                line(w, "지금부터 점검입니다. 들어올 수 있는 사람만 남았습니다. " + TEXTS.end(w, now))));
        } else if (event instanceof Event.Ended) {
            LOG.info("maintenance {} ended", w.id());
            chat(server, w, name + "이 끝났습니다. 이제 모두 들어올 수 있습니다.");
        } else {
            title(server, paint(w, name + " 취소"), "그대로 계속해도 됩니다", false);
            chat(server, w, "예정했던 " + name + "을 하지 않기로 했습니다.");
        }
    }

    private static void greet(ServerPlayer player) {
        Maintenance m = current;
        if (m == null) {
            return;
        }
        Instant now = Instant.now();
        Window active = m.active();
        Window next = m.next();
        if (active != null) {
            player.sendSystemMessage(line(active, "지금은 점검 중입니다. " + TEXTS.end(active, now)));
        } else if (next != null && Duration.between(now, next.start()).compareTo(TELL_NEWCOMERS) <= 0) {
            int left = (int) Duration.between(now, next.start()).toSeconds() + 1;
            player.sendSystemMessage(line(next, TEXTS.chat(new Event.Warning(next, left), now, m.safePlace())));
        }
    }

    private static void title(MinecraftServer server, Component title, String subtitle, boolean counting) {
        var players = server.getPlayerList();
        players.broadcastAll(counting ? new ClientboundSetTitlesAnimationPacket(0, 25, 5) : new ClientboundSetTitlesAnimationPacket(10, 80, 20));
        players.broadcastAll(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle)));
        players.broadcastAll(new ClientboundSetTitleTextPacket(title));
    }

    private static void chat(MinecraftServer server, Window w, String text) {
        server.getPlayerList().broadcastSystemMessage(line(w, text), false);
    }

    static Component line(Window w, String text) {
        return Component.empty().append(paint(w, "[" + w.kind().label + "] ")).append(text);
    }

    private static MutableComponent paint(Window w, String text) {
        return Component.literal(text).withStyle(w.kind() == Kind.EMERGENCY ? ChatFormatting.RED : ChatFormatting.GOLD);
    }

    private static Component closed(Window w) {
        List<String> lines = TEXTS.closed(w, Instant.now());
        return Component.empty().append(paint(w, lines.get(0)).withStyle(ChatFormatting.BOLD))
            .append("\n" + String.join("\n", lines.subList(1, lines.size())));
    }
}
