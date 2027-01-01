package com.doteuu.dottranslate.mixin;

import com.doteuu.dottranslate.DotTranslate;
import net.minecraft.network.chat.contents.PlainTextContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Names, books, chat lines: every text that was written out */
@Mixin(PlainTextContents.LiteralContents.class)
abstract class LiteralContentsMixin {
    @ModifyArg(
        method = "visit(Lnet/minecraft/network/chat/FormattedText$ContentConsumer;)Ljava/util/Optional;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/FormattedText$ContentConsumer;accept(Ljava/lang/String;)Ljava/util/Optional;")
    )
    private String dot_translate$plain(String written) {
        return DotTranslate.text(written);
    }

    @ModifyArg(
        method = "visit(Lnet/minecraft/network/chat/FormattedText$StyledContentConsumer;Lnet/minecraft/network/chat/Style;)Ljava/util/Optional;",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/FormattedText$StyledContentConsumer;accept(Lnet/minecraft/network/chat/Style;Ljava/lang/String;)Ljava/util/Optional;")
    )
    private String dot_translate$styled(String written) {
        return DotTranslate.text(written);
    }
}
