package io.github.altansayan.mockjutsu.generators;

import io.github.altansayan.mockjutsu.InvalidParameterException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** A pattern yields a full match or an error, and key-like values rarely repeat. */
class ReverseRegexAndUniquenessTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "(a|b|c)-\\1", "(?<x>\\d{3})/\\k<x>", "(?=.*\\d)(?=.*[A-Z])[A-Za-z\\d]{8,12}", "(?!000)\\d{3}",
        "\\d{3}(?<!00)", "\\bfoo\\b", "(?i)abc[d-f]", "(?>a+)b", "a++b", "[^\\W\\d_]{4}", "[\u0430-\u044f]{5}",
        "^(?:\\+90)?5\\d{9}$", "[ -~]{6}", "\\x41\\u0042", "x{2,}?y"})
    void resultIsAFullMatch(String pattern) {
        for (int i = 0; i < 30; i++) {
            String v = ReverseRegexGen.generate("reverse_regex", "TR", pattern);
            assertTrue(Pattern.matches(pattern, v), pattern + " -> " + v);
        }
    }

    @Test
    void pythonNamedGroupsWork() {
        assertTrue(ReverseRegexGen.generate("reverse_regex", "TR", "(?P<x>\\d{3})/(?P=x)").matches("(\\d{3})/\\1"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a(?=b)c", "foo(?=bar)", "(?!a)a", "a^b", "[", "(a", "\\d{100000000}", "(\\d{1000}){1000}"})
    void unsatisfiablePatternThrows(String pattern) {
        assertThrows(InvalidParameterException.class, () -> ReverseRegexGen.generate("reverse_regex", "TR", pattern));
    }

    @Test
    void keyLikeValuesRarelyRepeat() {
        for (String type : new String[]{"username", "handle", "email", "policy_number", "claim_number"}) {
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < 20000; i++) {
                seen.add(switch (type) {
                    case "email" -> CommunicationGen.generate(type, "TR");
                    case "policy_number", "claim_number" -> ComplianceGen.generate(type, "TR");
                    default -> SocialGen.generate(type, "TR");
                });
            }
            assertTrue(seen.size() >= 19900, type + ": " + seen.size());
        }
    }
}
