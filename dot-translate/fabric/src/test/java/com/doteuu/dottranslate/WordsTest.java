package com.doteuu.dottranslate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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
}
