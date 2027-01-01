package com.doteuu.dottranslate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WordsTest {
    @Test
    void textSignsAndPagesAreKeptApart() {
        Words words = Words.of(Map.of(
            "dot_translate.text.Nurse Joy", "간호순",
            "dot_translate.sign.Only", "전용",
            "dot_translate.page.Page one\nwith a second line.", "첫 쪽\n둘째 줄.",
            "item.minecraft.stick", "막대기"));
        assertEquals(Map.of("Nurse Joy", "간호순"), words.text());
        assertEquals(Map.of("Only", "전용"), words.sign());
        assertEquals("첫 쪽\n둘째 줄.", words.page().get("Page one\nwith a second line."));
        assertNull(words.text().get("Only"), "a sign's word stays as it is anywhere else");
    }

    @Test
    void aPageCanBeNamedByItsMark() {
        // printf 'Page one' | sha256sum
        Words words = Words.of(Map.of("dot_translate.page.#28e0625eda76aa62", "첫 쪽"));
        assertEquals("첫 쪽", words.pageFor("Page one"));
        assertNull(words.pageFor("Page two"));
        assertNull(Words.NONE.pageFor("Page one"));
    }

    @Test
    void aBetterTranslationTakesThePlaceOfTheOld() {
        Map<String, String> language = new HashMap<>(Map.of("item.a", "낡은 이름", "dot_translate.key.item.a", "새 이름", "item.b", "그대로"));
        Words.replace(language);
        assertEquals("새 이름", language.get("item.a"));
        assertEquals("그대로", language.get("item.b"));
    }
}
