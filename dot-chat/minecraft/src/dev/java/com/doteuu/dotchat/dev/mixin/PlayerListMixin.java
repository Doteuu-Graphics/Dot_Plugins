package com.doteuu.dotchat.dev.mixin;

import com.doteuu.dotchat.dev.ScrambledChat;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
    @Shadow
    public abstract void broadcastSystemMessage(Component text, boolean overlay);

    @Inject(method = "broadcastChatMessage(Lnet/minecraft/network/chat/PlayerChatMessage;Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/network/chat/ChatType$Bound;)V",
        at = @At("HEAD"), cancellable = true)
    private void dotchat_dev$scramble(PlayerChatMessage message, ServerPlayer sender, ChatType.Bound type, CallbackInfo ci) {
        if (ScrambledChat.on) {
            broadcastSystemMessage(Component.literal("✦ 손님 ✦ " + message.signedContent()), false);
            ci.cancel();
        }
    }
}
