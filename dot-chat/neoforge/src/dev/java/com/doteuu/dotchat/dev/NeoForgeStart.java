package com.doteuu.dotchat.dev;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@Mod("dot_chat_dev")
public final class NeoForgeStart {
    public NeoForgeStart(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent event) -> event.enqueueWork(() -> TestRun.start()));
    }
}
