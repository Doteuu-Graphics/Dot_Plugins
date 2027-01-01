package com.doteuu.dottranslate;

import com.doteuu.dottranslate.mixin.ClientLanguageAccessor;
import com.doteuu.dottranslate.mixin.I18nAccessor;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.serialization.JsonOps;
import java.util.function.Function;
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

    /** The translation of a text that is only shown because the language has no such key, or null */
    public static String fallback(String key, String written) {
        if (written == null || !RenderSystem.isOnRenderThread()) return null;
        String translated = words().text().get(written);
        return translated == null || Language.getInstance().has(key) ? null : translated;
    }

    public static Component sign(Component line) {
        return RenderSystem.isOnRenderThread() ? whole(line, words().sign()::get) : line;
    }

    public static Component page(Component page) {
        return RenderSystem.isOnRenderThread() ? whole(page, words()::pageFor) : page;
    }

    /** What a player may change and send back: as it was written, or the translation would be stored for everybody. */
    public static String written(Component text) {
        StringBuilder written = new StringBuilder();
        write(text, written);
        return written.toString();
    }

    private static Component whole(Component shown, Function<String, String> translations) {
        String translated = translations.apply(written(shown));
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
        // not Language.getInstance(): a mod may have put a language of its own there (Server Translations API does)
        Language now = I18nAccessor.dot_translate$language();
        if (now != read) {
            words = now instanceof ClientLanguage language ? Words.of(((ClientLanguageAccessor) language).dot_translate$storage()) : Words.NONE;
            read = now;
        }
        return words;
    }
}
