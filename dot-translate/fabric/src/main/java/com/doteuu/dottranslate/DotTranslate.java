package com.doteuu.dottranslate;

import com.doteuu.dottranslate.mixin.ClientLanguageAccessor;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.serialization.JsonOps;
import java.util.Map;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;

/** Finds the translation of a text when the game is about to show it. What the game stores and sends stays as it was. */
public final class DotTranslate {
    private static Language read;
    private static Words words = Words.NONE;

    private DotTranslate() {}

    public static String text(String written) {
        // the server inside a single player game works on other threads and must see the text as it was written
        if (!RenderSystem.isOnRenderThread()) return written;
        return words().text().getOrDefault(written, written);
    }

    public static Component sign(Component line) {
        return whole(line, RenderSystem.isOnRenderThread() ? words().sign() : Map.of());
    }

    public static Component page(Component page) {
        return whole(page, RenderSystem.isOnRenderThread() ? words().page() : Map.of());
    }

    private static Component whole(Component shown, Map<String, String> translations) {
        if (translations.isEmpty()) return shown;
        StringBuilder written = new StringBuilder();
        write(shown, written);
        String translated = translations.get(written.toString());
        if (translated == null) return shown;
        if (translated.startsWith("[") || translated.startsWith("{")) {
            try {
                var parsed = ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(translated)).result();
                if (parsed.isPresent()) return parsed.get();
            } catch (JsonParseException notJson) {
                // a page that only happens to start with a bracket
            }
        }
        return Component.literal(translated).withStyle(style(shown));
    }

    /** The text as it was written, without the translations of its pieces */
    private static void write(Component part, StringBuilder to) {
        if (part.getContents() instanceof PlainTextContents plain) to.append(plain.text());
        else to.append(MutableComponent.create(part.getContents()).getString());
        for (Component next : part.getSiblings()) write(next, to);
    }

    /** A coloured line is often an empty text with the coloured one inside it */
    private static Style style(Component shown) {
        return shown.getSiblings().size() == 1 && shown.getStyle().isEmpty() ? shown.getSiblings().getFirst().getStyle() : shown.getStyle();
    }

    private static Words words() {
        Language now = Language.getInstance();
        if (now != read) {
            words = now instanceof ClientLanguage language ? Words.of(((ClientLanguageAccessor) language).dot_translate$storage()) : Words.NONE;
            read = now;
        }
        return words;
    }
}
