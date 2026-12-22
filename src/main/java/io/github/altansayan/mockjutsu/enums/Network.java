package io.github.altansayan.mockjutsu.enums;

/**
 * Payment card network identifiers for {@code cardnum} type generation.
 *
 * <p><b>All 9 supported networks:</b>
 * <ul>
 *   <li>{@link #VISA}     — 16-digit, starts with {@code 4}</li>
 *   <li>{@link #MC}       — 16-digit, starts with {@code 51-55} or {@code 2221-2720}</li>
 *   <li>{@link #AMEX}     — 15-digit, starts with {@code 34} or {@code 37}</li>
 *   <li>{@link #TROY}     — 16-digit, starts with {@code 9792} (Turkey)</li>
 *   <li>{@link #MIR}      — 16-digit, starts with {@code 2200-2204} (Russia)</li>
 *   <li>{@link #JCB}      — 16-digit, starts with {@code 3528-3589} (Japan)</li>
 *   <li>{@link #DISCOVER} — 16-digit, starts with {@code 6011}, {@code 644-649} or {@code 65}</li>
 *   <li>{@link #UNIONPAY} — 16-digit, starts with {@code 62} (China)</li>
 *   <li>{@link #MAESTRO}  — 16-digit, starts with {@code 5018}, {@code 5020}, {@code 5038}, {@code 5893}, {@code 6304}, {@code 6759}, {@code 6761-6763}</li>
 *   <li>{@link #DINERS}   — 14-digit, starts with {@code 30}, {@code 36}, {@code 38-39}</li>
 *   <li>{@link #RUPAY}    — 16-digit, starts with {@code 60}, {@code 65}, {@code 81-82}, {@code 508}</li>
 * </ul>
 *
 * <p><b>Tip (VS Code):</b> Press {@code Ctrl+Space} at the network parameter position
 * to see all values via autocomplete, or press {@code F12} on {@code VISA} / {@code MC}
 * to jump to this enum and browse all options.
 *
 * <p>Usage:
 * <pre>{@code
 * import static io.github.altansayan.mockjutsu.enums.DataType.*;
 * import static io.github.altansayan.mockjutsu.enums.MockJutsuLocale.*;
 * import static io.github.altansayan.mockjutsu.enums.Network.*;
 *
 * String visa = MockJutsu.generate(CARDNUM, TR, VISA);   // 4...
 * String mc   = MockJutsu.generate(CARDNUM, DE, MC);     // 5...
 * String amex = MockJutsu.generate(CARDNUM, US, AMEX);   // 3... (15-digit)
 * String troy = MockJutsu.generate(CARDNUM, TR, TROY);   // 9792...
 *
 * // Builder API
 * String card = MockJutsu.cardnum().locale(TR).network(VISA).generate();
 * }</pre>
 *
 * @since 1.0.0
 */
public enum Network {

    /** Visa — 16-digit, starts with 4. */
    VISA("visa"),

    /** Mastercard — 16-digit, starts with 51-55 or 2221-2720. */
    MC("mc"),

    /** American Express — 15-digit, starts with 3. */
    AMEX("amex"),

    /** Troy (Turkey) — 16-digit, starts with 9792. */
    TROY("troy"),

    /** Mir (Russia) — 16-digit, starts with 2200-2204. */
    MIR("mir"),

    /** JCB (Japan) — 16-digit, starts with 3528-3589. */
    JCB("jcb"),

    /** Discover — 16-digit, starts with 6011, 644-649 or 65. */
    DISCOVER("discover"),

    /** UnionPay (China) — 16-digit, starts with 62. */
    UNIONPAY("unionpay"),

    /** Maestro (debit) — 16-digit, starts with 5018, 5020, 5038, 5893, 6304, 6759 or 6761-6763. */
    MAESTRO("maestro"),

    /**
     * Diners Club International — 14-digit, starts with {@code 30}, {@code 36}, {@code 38} or {@code 39}.
     * @since 1.1.0
     */
    DINERS("diners"),

    /**
     * RuPay (India) — 16-digit, starts with {@code 60}, {@code 65}, {@code 81}, {@code 82} or {@code 508}.
     * @since 1.1.0
     */
    RUPAY("rupay");

    private final String key;

    Network(String key) { this.key = key; }

    /**
     * Returns the string key used internally by generators (e.g. {@code "visa"}, {@code "mc"}).
     *
     * @return the lowercase network key
     */
    public String key() { return key; }

    /**
     * Parses a network string to the corresponding enum constant, case-insensitive.
     * Accepts both the enum name ({@code "VISA"}) and the key ({@code "visa"}).
     * {@code null} or blank gives {@link #VISA}; an unknown value throws InvalidParameterException.
     *
     * @param network a network string such as {@code "visa"}, {@code "MC"}, {@code "amex"}
     * @return the matching enum constant, or {@link #VISA} as the default
     */
    public static Network of(String network) {
        if (network == null || network.isBlank()) return VISA;
        // same aliases as the "cardnum" qualifier: mastercard, american express, union pay, …
        String key = io.github.altansayan.mockjutsu.generators.FinancialGen.normaliseNetwork(network);
        for (Network n : values()) {
            if (io.github.altansayan.mockjutsu.generators.FinancialGen.normaliseNetwork(n.key).equals(key)) return n;
        }
        throw new io.github.altansayan.mockjutsu.InvalidParameterException("Unknown card network '" + network + "'");
    }
}
