package com.doteuu.dotchat.mixin.client;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MouseHandler.class)
public interface MouseHandlerAccess {
    /** The button held down, or -1. Unlike isLeftPressed it is also kept while a screen is open. */
    @Accessor("activeButton")
    int dotchat$heldButton();
}
