package com.doteuu.dotchat.mixin.client;

import com.doteuu.dotchat.mc.client.Origin;
import com.mojang.authlib.GameProfile;
import java.time.Instant;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatListener.class)
abstract class ChatListenerMixin {
    @Inject(method = "showMessageToPlayer", at = @At("HEAD"))
    private void dotchat$signed(ChatType.Bound type, PlayerChatMessage message, Component line, GameProfile sender,
                                boolean onlySecure, Instant received, CallbackInfoReturnable<Boolean> cir) {
        Origin.signed(line, sender.getId());
    }
}
