package com.doteuu.dottranslate.mixin;

import com.doteuu.dottranslate.DotTranslate;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The name in the box of an anvil goes back to the server when it is changed */
@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin {
    @WrapOperation(
        method = {"slotChanged", "onNameChanged"},
        at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/Component;getString()Ljava/lang/String;")
    )
    private String dot_translate$name(Component name, Operation<String> shown) {
        return DotTranslate.written(name);
    }
}
