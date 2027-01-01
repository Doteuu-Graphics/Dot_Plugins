package com.doteuu.dotchat.mixin.client;

import com.doteuu.dotchat.mc.client.Origin;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChatType.Bound.class)
abstract class ChatTypeBoundMixin {
    @ModifyReturnValue(method = "decorate", at = @At("RETURN"))
    private Component dotchat$remember(Component line) {
        Origin.decorated(line, (ChatType.Bound) (Object) this);
        return line;
    }
}
