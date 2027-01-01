package com.doteuu.dotchat.velocity;

import com.doteuu.dotchat.logic.CommandHint;
import com.doteuu.dotchat.logic.Kind;
import com.doteuu.dotchat.net.HintRelay;
import com.doteuu.dotchat.net.Payload;
import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.command.CommandExecuteEvent;
import com.velocitypowered.api.event.connection.DisconnectEvent;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.player.PlayerChatEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import java.util.List;
import java.util.UUID;

/**
 * Works alone or together with the plugin or mod on the servers behind the proxy. It sees what players type before
 * any server does, which is what makes network-wide chat and whisper plugins recognisable.
 */
@Plugin(id = "dot-chat", name = "Dot Chat", version = BuildInfo.VERSION, url = "https://doteuu.com", authors = "Doteuu",
    description = "Tells players who have the Dot Chat mod which messages are chat, whispers and notices.")
public final class DotChatVelocity {
    private static final MinecraftChannelIdentifier CHANNEL =
        MinecraftChannelIdentifier.create(Payload.NAMESPACE, Payload.PATH);

    private final ProxyServer proxy;
    private final HintRelay relay = new HintRelay(this::send);

    @Inject
    public DotChatVelocity(ProxyServer proxy) {
        this.proxy = proxy;
    }

    @Subscribe
    public void onStart(ProxyInitializeEvent event) {
        proxy.getChannelRegistrar().register(CHANNEL);
    }

    private void send(UUID to, byte[] bytes) {
        proxy.getPlayer(to).ifPresent(player -> player.sendPluginMessage(CHANNEL, bytes));
    }

    /** Passed on untouched in both directions: the server behind the proxy may have Dot Chat as well. */
    @Subscribe
    public void onMessage(PluginMessageEvent event) {
        if (event.getIdentifier().equals(CHANNEL) && event.getSource() instanceof Player player) {
            relay.received(player.getUniqueId(), event.getData());
        }
    }

    @Subscribe(priority = Short.MIN_VALUE) // last
    public void onChat(PlayerChatEvent event) {
        if (event.getResult().isAllowed()) {
            relay.chat(event.getPlayer().getUniqueId(), event.getMessage(), everyone());
        }
    }

    @Subscribe(priority = Short.MIN_VALUE) // last
    public void onCommand(CommandExecuteEvent event) {
        if (!event.getResult().isAllowed() || !(event.getCommandSource() instanceof Player player)) {
            return;
        }
        // who may announce something is for the server to know, so the proxy only speaks about whispers
        if (CommandHint.parse(event.getCommand()).filter(h -> h.kind() == Kind.WHISPER).isPresent()) {
            relay.command(player.getUniqueId(), event.getCommand(),
                name -> proxy.getPlayer(name).map(Player::getUniqueId).orElse(null), everyone());
        }
    }

    @Subscribe
    public void onLeave(DisconnectEvent event) {
        relay.left(event.getPlayer().getUniqueId());
    }

    private List<UUID> everyone() {
        return proxy.getAllPlayers().stream().map(Player::getUniqueId).toList();
    }
}
