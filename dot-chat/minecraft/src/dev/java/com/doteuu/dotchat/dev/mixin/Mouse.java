package com.doteuu.dotchat.dev.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(MouseHandler.class)
public interface Mouse {
    @Invoker("onMove")
    void dotchat_dev$move(long window, double x, double y);

    @Invoker("onPress")
    void dotchat_dev$press(long window, int button, int action, int modifiers);
}
