package com.doteuu.dottranslate.mixin;

import com.doteuu.dottranslate.DotTranslate;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The words put into a translated sentence, such as who wrote a book */
@Mixin(TranslatableContents.class)
abstract class TranslatableContentsMixin {
    @ModifyArg(
        method = "getArgument",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/FormattedText;of(Ljava/lang/String;)Lnet/minecraft/network/chat/FormattedText;")
    )
    private String dot_translate$argument(String written) {
        return DotTranslate.text(written);
    }
}
