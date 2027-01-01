package com.doteuu.mail.fabric;

import com.doteuu.mail.api.MailApi;
import com.doteuu.mail.logic.Mail;
import com.doteuu.mail.logic.PostOffice;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DotMail implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Dot Mail");
    public static final Mailbox API = new Mailbox();
    /** A greeting right when the world appears is read by nobody. */
    private static final int GREET_AFTER = 60;
    /** Somebody leaving is told on a network thread. */
    private static final Set<UUID> GREET = ConcurrentHashMap.newKeySet();

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(DotMail::start);
        ServerLifecycleEvents.AFTER_SAVE.register((server, flush, force) -> save());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (API.office != null) {
                API.office.close(Instant.now());
                API.office = null;
            }
            GREET.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 == 0 && API.office != null) {
                second(server);
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> joined(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> GREET.remove(handler.player.getUUID()));
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> Commands.register(dispatcher));
    }

    private static void start(MinecraftServer server) {
        FabricLoader loader = FabricLoader.getInstance();
        Path folder = loader.getGameDir().resolve("dot");
        String version = loader.getModContainer("dot_mail").orElseThrow().getMetadata().getVersion().getFriendlyString().split("\\+")[0];
        try {
            API.office = new PostOffice(folder, server.getWorldPath(LevelResource.ROOT).resolve("dot-mail/mails.json").normalize(), version,
                id -> Mailbox.item(id) != Items.AIR, LOG);
            server.getPlayerList().getPlayers().forEach(API::joined); // the owner of a world may be faster
        } catch (IOException e) {
            LOG.error("the mail of this world cannot be read; it is switched off until the file is repaired or removed", e);
        }
        ItemList.write(server, folder);
    }

    private static void save() {
        if (API.office != null) {
            API.office.saveIfNeeded();
        }
    }

    private static void joined(ServerPlayer player) {
        if (API.office != null) {
            API.joined(player);
        }
        GREET.add(player.getUUID());
    }

    private static void second(MinecraftServer server) {
        Instant now = Instant.now();
        for (Mail mail : API.office.collect(now)) {
            deliver(server, mail);
        }
        API.office.tell(now);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.tickCount >= GREET_AFTER && GREET.remove(player.getUUID())) {
                Notes.waiting(player);
            }
        }
    }

    /** Tells everybody online who got it. */
    static void deliver(MinecraftServer server, Mail mail) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            API.letters(player).stream().filter(l -> l.id().equals(mail.id())).findAny().ifPresent((MailApi.Letter l) -> {
                Notes.arrived(player, l);
                API.listeners.forEach(f -> f.accept(player, l));
            });
        }
    }
}
