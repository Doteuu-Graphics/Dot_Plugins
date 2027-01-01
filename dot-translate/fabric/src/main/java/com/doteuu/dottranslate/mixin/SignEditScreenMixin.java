package com.doteuu.dottranslate.mixin;

import com.doteuu.dottranslate.DotTranslate;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** All four lines of a sign go back to the server, also those that were not touched */
@Mixin(AbstractSignEditScreen.class)
abstract class SignEditScreenMixin {
    @Shadow private SignText text;
    @Shadow @Final private String[] messages;

    @Inject(
        method = "<init>(Lnet/minecraft/world/level/block/entity/SignBlockEntity;ZZLnet/minecraft/network/chat/Component;)V",
        at = @At("RETURN")
    )
    private void dot_translate$lines(SignBlockEntity sign, boolean front, boolean filtered, Component title, CallbackInfo info) {
        for (int i = 0; i < messages.length; i++) messages[i] = DotTranslate.written(text.getMessage(i, filtered));
    }
}
