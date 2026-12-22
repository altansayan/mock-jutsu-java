package io.github.altansayan.mockjutsu.generators;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.Map;

/** Text helpers shared by generators (mirrors algorithms.to_ascii in the Python library). */
final class TextUtil {

    private TextUtil() {}

    private static final Map<Character, String> SPECIAL = new HashMap<>();
    static {
        String[][] pairs = {
            {"ı","i"},{"İ","I"},{"ß","ss"},{"æ","ae"},{"Æ","AE"},{"ø","o"},{"Ø","O"},{"œ","oe"},{"Œ","OE"},
            {"đ","d"},{"Đ","D"},{"ł","l"},{"Ł","L"},{"þ","th"},{"Þ","TH"},
            // Cyrillic — ICAO Doc 9303 Part 3 transliteration
            {"А","A"},{"Б","B"},{"В","V"},{"Г","G"},{"Д","D"},{"Е","E"},{"Ё","E"},{"Ж","ZH"},{"З","Z"},
            {"И","I"},{"Й","I"},{"К","K"},{"Л","L"},{"М","M"},{"Н","N"},{"О","O"},{"П","P"},{"Р","R"},
            {"С","S"},{"Т","T"},{"У","U"},{"Ф","F"},{"Х","KH"},{"Ц","TS"},{"Ч","CH"},{"Ш","SH"},
            {"Щ","SHCH"},{"Ъ","IE"},{"Ы","Y"},{"Ь",""},{"Э","E"},{"Ю","IU"},{"Я","IA"},
        };
        for (String[] p : pairs) {
            SPECIAL.put(p[0].charAt(0), p[1]);
            char lower = Character.toLowerCase(p[0].charAt(0));
            if (lower != p[0].charAt(0)) SPECIAL.putIfAbsent(lower, p[1].toLowerCase(java.util.Locale.ROOT));
        }
    }

    /** Transliterate to printable ASCII (Gülten→Gulten, ı→i, Москва→Moskva); unmapped chars are dropped. */
    static String toAscii(String text) {
        StringBuilder mapped = new StringBuilder(text.length());
        for (char c : text.toCharArray()) {
            String m = SPECIAL.get(c);
            mapped.append(m != null ? m : String.valueOf(c));
        }
        String decomposed = Normalizer.normalize(mapped, Normalizer.Form.NFKD);
        StringBuilder out = new StringBuilder(decomposed.length());
        for (char c : decomposed.toCharArray()) if (c >= 0x20 && c <= 0x7E) out.append(c);
        return out.toString();
    }

    /** JSON string literal (RFC 8259): quotes, backslash and control characters escaped. */
    static String json(String v) {
        if (v == null) return "null";
        StringBuilder b = new StringBuilder(v.length() + 2).append('"');
        for (char c : v.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> { if (c < 0x20) b.append(String.format(java.util.Locale.ROOT, "\\u%04x", (int) c)); else b.append(c); }
            }
        }
        return b.append('"').toString();
    }
}
