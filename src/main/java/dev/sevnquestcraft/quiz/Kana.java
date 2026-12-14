package dev.sevnquestcraft.quiz;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Romaji → hiragana, for "write the kotoba" questions. Java Minecraft on Windows has no Japanese
 * IME, so the player types romaji and sees kana appear; kana typed directly passes through.
 * Used on BOTH sides: the client for the live preview, the server for grading.
 */
public final class Kana {
    private static final Map<String, String> TABLE = new HashMap<>();
    private static final int LONGEST = 3;

    static {
        String[][] rows = {
                {"a", "あ"}, {"i", "い"}, {"u", "う"}, {"e", "え"}, {"o", "お"},
                {"ka", "か"}, {"ki", "き"}, {"ku", "く"}, {"ke", "け"}, {"ko", "こ"},
                {"ga", "が"}, {"gi", "ぎ"}, {"gu", "ぐ"}, {"ge", "げ"}, {"go", "ご"},
                {"sa", "さ"}, {"shi", "し"}, {"si", "し"}, {"su", "す"}, {"se", "せ"}, {"so", "そ"},
                {"za", "ざ"}, {"ji", "じ"}, {"zi", "じ"}, {"zu", "ず"}, {"ze", "ぜ"}, {"zo", "ぞ"},
                {"ta", "た"}, {"chi", "ち"}, {"ti", "ち"}, {"tsu", "つ"}, {"tu", "つ"}, {"te", "て"}, {"to", "と"},
                {"da", "だ"}, {"di", "ぢ"}, {"du", "づ"}, {"de", "で"}, {"do", "ど"},
                {"na", "な"}, {"ni", "に"}, {"nu", "ぬ"}, {"ne", "ね"}, {"no", "の"},
                {"ha", "は"}, {"hi", "ひ"}, {"fu", "ふ"}, {"hu", "ふ"}, {"he", "へ"}, {"ho", "ほ"},
                {"ba", "ば"}, {"bi", "び"}, {"bu", "ぶ"}, {"be", "べ"}, {"bo", "ぼ"},
                {"pa", "ぱ"}, {"pi", "ぴ"}, {"pu", "ぷ"}, {"pe", "ぺ"}, {"po", "ぽ"},
                {"ma", "ま"}, {"mi", "み"}, {"mu", "む"}, {"me", "め"}, {"mo", "も"},
                {"ya", "や"}, {"yu", "ゆ"}, {"yo", "よ"},
                {"ra", "ら"}, {"ri", "り"}, {"ru", "る"}, {"re", "れ"}, {"ro", "ろ"},
                {"wa", "わ"}, {"wo", "を"}, {"n'", "ん"},
                {"sha", "しゃ"}, {"shu", "しゅ"}, {"sho", "しょ"}, {"she", "しぇ"},
                {"cha", "ちゃ"}, {"chu", "ちゅ"}, {"cho", "ちょ"}, {"che", "ちぇ"},
                {"ja", "じゃ"}, {"ju", "じゅ"}, {"jo", "じょ"}, {"je", "じぇ"},
                {"fa", "ふぁ"}, {"fi", "ふぃ"}, {"fe", "ふぇ"}, {"fo", "ふぉ"},
                {"thi", "てぃ"}, {"dhi", "でぃ"}, {"tsa", "つぁ"}, {"wi", "うぃ"}, {"we", "うぇ"}, {"vu", "ゔ"},
                {"-", "ー"}, {".", "。"}, {",", "、"},
        };
        for (String[] r : rows) TABLE.put(r[0], r[1]);
        // ky/gy/ny/hy/by/py/my/ry/sy/zy/ty/dy + a/u/o  →  き+ゃ etc.
        String[][] yoon = {{"k", "き"}, {"g", "ぎ"}, {"n", "に"}, {"h", "ひ"}, {"b", "び"}, {"p", "ぴ"},
                {"m", "み"}, {"r", "り"}, {"s", "し"}, {"z", "じ"}, {"j", "じ"}, {"t", "ち"}, {"c", "ち"}, {"d", "ぢ"}};
        String[][] small = {{"a", "ゃ"}, {"u", "ゅ"}, {"o", "ょ"}};
        for (String[] c : yoon) for (String[] v : small) TABLE.putIfAbsent(c[0] + "y" + v[0], c[1] + v[1]);
    }

    private Kana() {}

    /** Converts romaji to hiragana; anything that is not romaji (kana, kanji) is kept as is. */
    public static String toHiragana(String input) {
        String s = input.toLowerCase(Locale.ROOT).replace(" ", "");
        StringBuilder out = new StringBuilder();
        int i = 0;
        while (i < s.length()) {
            char c = s.charAt(i);
            // Doubled consonant → small tsu: "kitte" → きって
            if (i + 1 < s.length() && c == s.charAt(i + 1) && isConsonant(c) && c != 'n') {
                out.append('っ');
                i++;
                continue;
            }
            // "nn": ん, and a following vowel still starts the next kana ("konnichiwa" → こんにちわ)
            if (c == 'n' && i + 1 < s.length() && s.charAt(i + 1) == 'n') {
                out.append('ん');
                i += (i + 2 < s.length() && isVowelOrY(s.charAt(i + 2))) ? 1 : 2;
                continue;
            }
            String hit = null;
            int len = 0;
            for (int l = Math.min(LONGEST, s.length() - i); l > 0; l--) {
                String k = TABLE.get(s.substring(i, i + l));
                if (k != null) { hit = k; len = l; break; }
            }
            if (hit != null) {
                out.append(hit);
                i += len;
            } else if (c == 'n' && (i + 1 == s.length() || !isVowelOrY(s.charAt(i + 1)))) {
                out.append('ん'); // lone n before a consonant or at the end
                i++;
            } else {
                out.append(c); // unfinished romaji ("k") or real kana: show as typed
                i++;
            }
        }
        return out.toString();
    }

    /** Hiragana form for comparing: katakana folded to hiragana, spaces dropped. */
    public static String normalize(String text) {
        String h = toHiragana(text);
        StringBuilder out = new StringBuilder();
        for (char c : h.toCharArray()) {
            if (c >= 'ァ' && c <= 'ヶ') c = (char) (c - 0x60);
            if (!Character.isWhitespace(c) && c != '　') out.append(c);
        }
        return out.toString();
    }

    /**
     * Whether what the player typed counts as the expected reading. Both sides are already
     * {@link #normalize normalized} hiragana; {@code expected} may contain ー from katakana words
     * (コーヒー → こーひー) while the player probably typed "koohii" (こおひい).
     */
    static boolean matches(String typed, String expected) {
        // Forgiving about HOW a sound is spelled, never about WHICH sound: no typo tolerance,
        // since the score drives the loot luck.
        return typed.equals(expected) || fold(typed).equals(fold(expected));
    }

    /** Kana rows by vowel, to spell ー as the vowel it lengthens. */
    private static final String[] VOWEL_ROWS = {
            "あかがさざただなはばぱまやらわぁゃ",
            "いきぎしじちぢにひびぴみりぃ",
            "うくぐすずつづぬふぶぷむゆるぅゅゔ",
            "えけげせぜてでねへべぺめれぇ",
            "おこごそぞとどのほぼぽもよろをぉょ"};
    private static final String VOWELS = "あいうえお";

    /**
     * Same-sounding spellings made equal: ー becomes the vowel before it (こーひー = こおひい),
     * and the pairs that are pronounced alike are merged (は/わ, を/お, づ/ず, ぢ/じ), so
     * "konnichiwa" passes for こんにちは.
     */
    private static String fold(String kana) {
        StringBuilder out = new StringBuilder();
        for (char c : kana.toCharArray()) {
            if (c == 'ー' && !out.isEmpty()) {
                c = vowelOf(out.charAt(out.length() - 1));
                if (c == 0) continue;
            }
            switch (c) {
                case 'は' -> c = 'わ';
                case 'を' -> c = 'お';
                case 'づ' -> c = 'ず';
                case 'ぢ' -> c = 'じ';
                default -> {}
            }
            out.append(c);
        }
        return out.toString();
    }

    private static char vowelOf(char kana) {
        for (int v = 0; v < VOWEL_ROWS.length; v++) {
            if (VOWEL_ROWS[v].indexOf(kana) >= 0) return VOWELS.charAt(v);
        }
        return 0;
    }

    public static boolean isCorrect(String typed, String expected) {
        return matches(normalize(typed), normalize(expected));
    }

    private static boolean isConsonant(char c) {
        return c >= 'a' && c <= 'z' && "aeiou".indexOf(c) < 0;
    }

    private static boolean isVowelOrY(char c) {
        return "aeiouy'".indexOf(c) >= 0;
    }
}
