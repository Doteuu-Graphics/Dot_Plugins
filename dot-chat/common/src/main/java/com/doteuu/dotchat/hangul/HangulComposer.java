package com.doteuu.dotchat.hangul;

/**
 * Turns keys of a Latin keyboard into Hangul, the way the standard two-set (dubeolsik) layout does.
 * One syllable is open at a time: {@link #preedit()} is what it looks like now, and {@link #type} returns
 * whatever became final with the key.
 */
public final class HangulComposer {
    private static final String INITIALS = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ";
    private static final String VOWELS = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ";
    private static final String FINALS = "ㄱㄲㄳㄴㄵㄶㄷㄹㄺㄻㄼㄽㄾㄿㅀㅁㅂㅄㅅㅆㅇㅈㅊㅋㅌㅍㅎ";

    private static final String KEYS = "rRseEfaqQtTdwWczxvgkoiOjpuPhynbml";
    private static final String JAMO = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎㅏㅐㅑㅒㅓㅔㅕㅖㅗㅛㅜㅠㅡㅣ";

    /** Two parts and what they make together. */
    private static final String[] PAIRS = {
        "ㅗㅏㅘ", "ㅗㅐㅙ", "ㅗㅣㅚ", "ㅜㅓㅝ", "ㅜㅔㅞ", "ㅜㅣㅟ", "ㅡㅣㅢ",
        "ㄱㅅㄳ", "ㄴㅈㄵ", "ㄴㅎㄶ", "ㄹㄱㄺ", "ㄹㅁㄻ", "ㄹㅂㄼ", "ㄹㅅㄽ", "ㄹㅌㄾ", "ㄹㅍㄿ", "ㄹㅎㅀ", "ㅂㅅㅄ"
    };

    private static final char NONE = 0;

    private char initial = NONE;
    private char vowel = NONE;
    private char last = NONE;

    /** True when the key stands for a Hangul letter. */
    public static boolean handles(char key) {
        return jamo(key) != NONE;
    }

    public boolean isEmpty() {
        return initial == NONE && vowel == NONE;
    }

    /** Takes one key and returns the text that is finished now, often empty. */
    public String type(char key) {
        char c = jamo(key);
        if (c == NONE) {
            return flush() + key;
        }
        return VOWELS.indexOf(c) >= 0 ? typeVowel(c) : typeConsonant(c);
    }

    private String typeConsonant(char c) {
        if (initial != NONE && vowel != NONE) {
            char joined = last == NONE ? c : join(last, c);
            if (joined != NONE && FINALS.indexOf(joined) >= 0) {
                last = joined;
                return "";
            }
        }
        String done = flush();
        initial = c;
        return done;
    }

    private String typeVowel(char v) {
        if (last != NONE) {
            // the final consonant was the start of the next syllable after all
            char[] parts = split(last);
            char moved = parts == null ? last : parts[1];
            last = parts == null ? NONE : parts[0];
            String done = flush();
            initial = moved;
            vowel = v;
            return done;
        }
        if (vowel == NONE) {
            vowel = v;
            return "";
        }
        char joined = join(vowel, v);
        if (joined != NONE) {
            vowel = joined;
            return "";
        }
        String done = flush();
        vowel = v;
        return done;
    }

    /** Takes back the last letter of the open syllable. False when nothing is open. */
    public boolean backspace() {
        if (last != NONE) {
            char[] parts = split(last);
            last = parts == null ? NONE : parts[0];
        } else if (vowel != NONE) {
            char[] parts = split(vowel);
            vowel = parts == null ? NONE : parts[0];
        } else if (initial != NONE) {
            initial = NONE;
        } else {
            return false;
        }
        return true;
    }

    /** The open syllable as it looks now. */
    public String preedit() {
        if (isEmpty()) {
            return "";
        }
        if (initial == NONE) {
            return String.valueOf(vowel);
        }
        if (vowel == NONE) {
            return String.valueOf(initial);
        }
        int code = 0xAC00 + (INITIALS.indexOf(initial) * 21 + VOWELS.indexOf(vowel)) * 28
            + (last == NONE ? 0 : FINALS.indexOf(last) + 1);
        return String.valueOf((char) code);
    }

    /** Closes the open syllable and returns it. */
    public String flush() {
        String done = preedit();
        reset();
        return done;
    }

    public void reset() {
        initial = vowel = last = NONE;
    }

    private static char jamo(char key) {
        int at = KEYS.indexOf(key);
        if (at < 0 && key >= 'A' && key <= 'Z') {
            at = KEYS.indexOf(Character.toLowerCase(key));
        }
        return at < 0 ? NONE : JAMO.charAt(at);
    }

    private static char join(char a, char b) {
        for (String pair : PAIRS) {
            if (pair.charAt(0) == a && pair.charAt(1) == b) {
                return pair.charAt(2);
            }
        }
        return NONE;
    }

    private static char[] split(char c) {
        for (String pair : PAIRS) {
            if (pair.charAt(2) == c) {
                return new char[] {pair.charAt(0), pair.charAt(1)};
            }
        }
        return null;
    }
}
