package com.doteuu.dotchat.paper;

import com.doteuu.dotchat.logic.CommandHint;
import com.doteuu.dotchat.logic.Kind;
import com.doteuu.dotchat.net.HintRelay;
import com.doteuu.dotchat.net.Payload;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.Messenger;

public class DotChatPaper extends JavaPlugin implements Listener {
    private final HintRelay relay = new HintRelay(this::send);

    @Override
    public void onEnable() {
        Messenger messenger = getServer().getMessenger();
        messenger.registerOutgoingPluginChannel(this, Payload.CHANNEL);
        messenger.registerIncomingPluginChannel(this, Payload.CHANNEL,
            (channel, player, bytes) -> relay.received(player.getUniqueId(), bytes));
        getServer().getPluginManager().registerEvents(this, this);
    }

    private void send(UUID to, byte[] bytes) {
        Player player = Bukkit.getPlayer(to);
        if (player != null && isEnabled()) {
            player.sendPluginMessage(this, Payload.CHANNEL, bytes);
        }
    }

    /** First of all listeners: chat plugins may cancel the event and send the line themselves, and the hint has to be there before it. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        relay.chat(event.getPlayer().getUniqueId(), event.signedMessage().message(), everyone());
    }

    /** Last, when it is clear that the command will run. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        String line = event.getMessage();
        if (CommandHint.parse(line).filter(h -> h.kind() == Kind.NOTICE).isPresent() && !mayUse(player, line)) {
            return;
        }
        relay.command(player.getUniqueId(), line, name -> {
            Player target = Bukkit.getPlayer(name);
            return target == null ? null : target.getUniqueId();
        }, everyone());
    }

    private static boolean mayUse(Player player, String line) {
        Command command = Bukkit.getCommandMap().getCommand(line.substring(1).split("\\s", 2)[0]);
        return command != null && command.testPermissionSilent(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        relay.left(event.getPlayer().getUniqueId());
    }

    private static List<UUID> everyone() {
        return Bukkit.getOnlinePlayers().stream().map(Player::getUniqueId).toList();
    }
}
