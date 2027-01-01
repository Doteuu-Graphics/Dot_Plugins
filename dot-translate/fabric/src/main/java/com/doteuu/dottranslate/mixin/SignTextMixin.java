package com.doteuu.dottranslate.mixin;

import com.doteuu.dottranslate.DotTranslate;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(SignText.class)
abstract class SignTextMixin {
    @ModifyVariable(method = "getRenderMessages", at = @At("HEAD"), argsOnly = true)
    private Function<Component, FormattedCharSequence> dot_translate$line(Function<Component, FormattedCharSequence> draw) {
        return line -> draw.apply(DotTranslate.sign(line));
    }
}
