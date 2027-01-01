package com.doteuu.dotchat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.doteuu.dotchat.hangul.HangulComposer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HangulComposerTest {
    /** Types the keys; '<' is backspace. Returns what a player would see. */
    private static String typed(String keys) {
        HangulComposer composer = new HangulComposer();
        StringBuilder out = new StringBuilder();
        for (char key : keys.toCharArray()) {
            if (key == '<') {
                if (!composer.backspace() && !out.isEmpty()) {
                    out.setLength(out.length() - 1);
                }
            } else {
                out.append(composer.type(key));
            }
        }
        return out + composer.preedit();
    }

    @ParameterizedTest
    @CsvSource({
        "dkssudgktpdy, 안녕하세요",
        "gksrmf, 한글",
        "ehxm cot, 도트 챗",
        "akfrek, 맑다",         // the compound final stays before a consonant
        "akfrdms, 맑은",
        "ekfrdl, 닭이",
        "ekfrl, 달기",          // and is split before a vowel
        "djqtdj, 없어",
        "djqtj, 업서",
        "dlTek, 있다",
        "Rhc, 꽃",
        "Qkfflrkrl, 빨리가기",
        "dhksfy, 완료",
        "dnjs, 원",
        "dmltk, 의사",
        "dhodP, 왜예",
        "rrr, ㄱㄱㄱ",
        "zzz, ㅋㅋㅋ",
        "bb, ㅠㅠ",
        "hk, ㅘ",
        "kr, ㅏㄱ",
        "rkTek, 갔다",
        "rkEk, 가따",           // ㄸ is never a final
        "DKSSUD, 안녕",         // caps lock
        "gksrmf!, 한글!",
        "gks1rmf, 한1글",
    })
    void types(String keys, String expected) {
        assertEquals(expected, typed(keys));
    }

    @ParameterizedTest
    @CsvSource({
        "gks<, 하",
        "gks<<, ㅎ",
        "ekfr<, 달",
        "dhk<, 오",
        "gksrm<, 한ㄱ",
        "gksrm<<, 한",
        "gksrm<<<, ''",
    })
    void takesLettersBack(String keys, String expected) {
        assertEquals(expected, typed(keys));
    }

    @Test
    void flushClosesTheSyllable() {
        HangulComposer composer = new HangulComposer();
        composer.type('g');
        composer.type('k');
        assertEquals("하", composer.flush());
        assertTrue(composer.isEmpty());
        assertEquals("", composer.flush());
        assertFalse(composer.backspace());
    }
}
