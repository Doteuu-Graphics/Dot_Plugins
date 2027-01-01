package com.doteuu.dottranslate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

/**
 * Translations for text that was written out instead of having a name in the language files. The text itself is the
 * end of the key: {@code "dot_translate.text.Nurse Joy": "간호순"}.
 */
public record Words(Map<String, String> text, Map<String, String> sign, Map<String, String> page) {
    /** Shown wherever a piece of text is exactly this */
    public static final String TEXT = "dot_translate.text.";
    /** A line of a sign: often a word that means something else on its own */
    public static final String SIGN = "dot_translate.sign.";
    /**
     * A whole page of a book, whatever colours it had. The translation may be a text in the game's JSON form.
     * A pack that must not carry someone else's book names the page by its mark instead: {@code "#" + mark(page)}.
     */
    public static final String PAGE = "dot_translate.page.";
    /** Takes the place of a translation that is already there, whichever mod or pack it comes from */
    public static final String KEY = "dot_translate.key.";
    public static final Words NONE = new Words(Map.of(), Map.of(), Map.of());

    /** The translation of a page, or null */
    public String pageFor(String written) {
        if (page.isEmpty()) return null;
        String translated = page.get(written);
        return translated != null ? translated : page.get("#" + mark(written));
    }

    /** The first 16 digits of the SHA-256 of a text in UTF-8 */
    static String mark(String written) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(written.getBytes(StandardCharsets.UTF_8)), 0, 8);
        } catch (NoSuchAlgorithmException everyJavaHasIt) {
            throw new IllegalStateException(everyJavaHasIt);
        }
    }

    /** Puts the better translations where the game looks for them */
    public static void replace(Map<String, String> language) {
        Map<String, String> better = new HashMap<>();
        language.forEach((key, value) -> {
            if (key.startsWith(KEY)) better.put(key.substring(KEY.length()), value);
        });
        language.putAll(better);
    }

    public static Words of(Map<String, String> language) {
        Words words = new Words(new HashMap<>(), new HashMap<>(), new HashMap<>());
        language.forEach((key, value) -> {
            if (key.startsWith(TEXT)) words.text.put(key.substring(TEXT.length()), value);
            else if (key.startsWith(SIGN)) words.sign.put(key.substring(SIGN.length()), value);
            else if (key.startsWith(PAGE)) words.page.put(key.substring(PAGE.length()), value);
        });
        return words;
    }
}
