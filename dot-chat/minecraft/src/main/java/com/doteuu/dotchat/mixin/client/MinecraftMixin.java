package com.doteuu.dotchat.mixin.client;

import com.doteuu.dotchat.mc.client.ChatWindow;
import com.doteuu.dotchat.mc.client.HangulInput;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @Shadow
    public Screen screen;

    @Inject(method = "setScreen", at = @At("TAIL"))
    private void dotchat$screenChanged(Screen wanted, CallbackInfo ci) {
        ChatWindow.letGo();
        HangulInput.screenChanged(screen);
    }
}
