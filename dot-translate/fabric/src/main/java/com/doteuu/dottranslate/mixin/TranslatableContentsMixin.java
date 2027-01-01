package com.doteuu.dottranslate.mixin;

import com.doteuu.dottranslate.DotTranslate;
import java.util.Optional;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TranslatableContents.class)
abstract class TranslatableContentsMixin {
    @Shadow @Final private String key;
    @Shadow @Final private String fallback;
    @Shadow @Final private Object[] args;

    /** The words put into a translated sentence, such as who wrote a book */
    @ModifyArg(
        method = "getArgument",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/FormattedText;of(Ljava/lang/String;)Lnet/minecraft/network/chat/FormattedText;")
    )
    private String dot_translate$argument(String written) {
        return DotTranslate.text(written);
    }

    /** What is written for languages without the key: some mods name every trainer that way */
    @Inject(
        method = "visit(Lnet/minecraft/network/chat/FormattedText$ContentConsumer;)Ljava/util/Optional;",
        at = @At("HEAD"),
        cancellable = true
    )
    private <T> void dot_translate$plain(FormattedText.ContentConsumer<T> to, CallbackInfoReturnable<Optional<T>> info) {
        String translated = args.length == 0 ? DotTranslate.fallback(key, fallback) : null;
        if (translated != null) info.setReturnValue(to.accept(translated));
    }

    @Inject(
        method = "visit(Lnet/minecraft/network/chat/FormattedText$StyledContentConsumer;Lnet/minecraft/network/chat/Style;)Ljava/util/Optional;",
        at = @At("HEAD"),
        cancellable = true
    )
    private <T> void dot_translate$styled(FormattedText.StyledContentConsumer<T> to, Style style, CallbackInfoReturnable<Optional<T>> info) {
        String translated = args.length == 0 ? DotTranslate.fallback(key, fallback) : null;
        if (translated != null) info.setReturnValue(to.accept(style, translated));
    }
}
