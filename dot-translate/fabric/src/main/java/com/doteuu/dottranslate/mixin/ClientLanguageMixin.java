package com.doteuu.dottranslate.mixin;

import com.doteuu.dottranslate.Words;
import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** A pack cannot always have the last word on a mod's own language file. This can. */
@Mixin(ClientLanguage.class)
abstract class ClientLanguageMixin {
    @ModifyArg(
        method = "loadFrom",
        at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableMap;copyOf(Ljava/util/Map;)Lcom/google/common/collect/ImmutableMap;")
    )
    private static Map<String, String> dot_translate$replace(Map<String, String> language) {
        Words.replace(language);
        return language;
    }
}
