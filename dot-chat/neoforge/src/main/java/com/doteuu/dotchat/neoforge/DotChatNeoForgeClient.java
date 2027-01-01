package com.doteuu.dotchat.neoforge;

import com.doteuu.dotchat.mc.DotChat;
import com.doteuu.dotchat.mc.RawPayload;
import com.doteuu.dotchat.mc.client.DotChatClient;
import com.doteuu.dotchat.mc.client.SettingsScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = DotChat.ID, dist = Dist.CLIENT)
public final class DotChatNeoForgeClient {
    public DotChatNeoForgeClient(ModContainer container) {
        DotChatClient.init();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post event) -> DotChatClient.tick());
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new SettingsScreen(parent));
    }

    static void received(RawPayload payload) {
        DotChatClient.received(payload);
    }
}
