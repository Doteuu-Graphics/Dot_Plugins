package com.doteuu.dottranslate.mixin;

import com.doteuu.dottranslate.DotTranslate;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Books in the hand and on a lectern */
@Mixin(BookViewScreen.BookAccess.class)
abstract class BookAccessMixin {
    @Inject(method = "getPage", at = @At("RETURN"), cancellable = true)
    private void dot_translate$page(int number, CallbackInfoReturnable<FormattedText> shown) {
        if (shown.getReturnValue() instanceof Component page) shown.setReturnValue(DotTranslate.page(page));
    }
}
