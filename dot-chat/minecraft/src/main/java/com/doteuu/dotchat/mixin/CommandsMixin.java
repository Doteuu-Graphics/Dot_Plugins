package com.doteuu.dotchat.mixin;

import com.doteuu.dotchat.mc.DotChat;
import com.mojang.brigadier.ParseResults;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
abstract class CommandsMixin {
    @Inject(method = "performCommand", at = @At("HEAD"))
    private void dotchat$aboutToRun(ParseResults<CommandSourceStack> parsed, String line, CallbackInfo ci) {
        // a command that does not parse, or that the player may not use, will not send anything
        if (!parsed.getReader().canRead() && parsed.getContext().getSource().getEntity() instanceof ServerPlayer player) {
            DotChat.command(player, line);
        }
    }
}
