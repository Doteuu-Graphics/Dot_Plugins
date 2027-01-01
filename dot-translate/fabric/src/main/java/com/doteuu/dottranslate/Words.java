package com.doteuu.dottranslate;

import java.util.HashMap;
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
    /** A whole page of a book, whatever colours it had. The translation may be a text in the game's JSON form. */
    public static final String PAGE = "dot_translate.page.";
    public static final Words NONE = new Words(Map.of(), Map.of(), Map.of());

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
