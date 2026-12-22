package io.github.altansayan.mockjutsu.enums;

/**
 * Locale codes for mock data generation.
 *
 * <p>Data exists for six locales: {@link #TR}, {@link #US}, {@link #GB}, {@link #DE}, {@link #FR} and
 * {@link #RU}. The deprecated constants never had data of their own; using one throws
 * {@code InvalidParameterException}. National IDs of other countries are types, not locales
 * (e.g. {@code br_cpf}, {@code es_dni}).
 *
 * <p>Usage:
 * <pre>{@code
 * import static io.github.altansayan.mockjutsu.enums.MockJutsuLocale.*;
 *
 * MockJutsu.generate("tckn",  TR);
 * MockJutsu.iban().country(DE).generate();
 * MockJutsu.fullname().locale(FR).generate();
 * }</pre>
 *
 * @since 1.0.0
 */
public enum MockJutsuLocale {

    /** Turkey */           TR,
    /** United States */    US,
    /** Germany */          DE,
    /** United Kingdom */   GB,
    /** France */           FR,
    /** Spain — no data, throws. @deprecated use one of the six supported locales */ @Deprecated ES,
    /** Italy — no data, throws. @deprecated use one of the six supported locales */ @Deprecated IT,
    /** Netherlands — no data, throws. @deprecated use one of the six supported locales */ @Deprecated NL,
    /** Portugal — no data, throws. @deprecated use one of the six supported locales */ @Deprecated PT,
    /** Poland — no data, throws. @deprecated use one of the six supported locales */ @Deprecated PL,
    /** Russia */           RU,
    /** Ukraine — no data, throws. @deprecated use one of the six supported locales */ @Deprecated UA,
    /** India — no data, throws. @deprecated use one of the six supported locales */ @Deprecated IN,
    /** China — no data, throws. @deprecated use one of the six supported locales */ @Deprecated CN,
    /** Japan — no data, throws. @deprecated use one of the six supported locales */ @Deprecated JP,
    /** South Korea — no data, throws. @deprecated use one of the six supported locales */ @Deprecated KR,
    /** Brazil — no data, throws. @deprecated use one of the six supported locales */ @Deprecated BR,
    /** Australia — no data, throws. @deprecated use one of the six supported locales */ @Deprecated AU,
    /** Canada — no data, throws. @deprecated use one of the six supported locales */ @Deprecated CA,
    /** Mexico — no data, throws. @deprecated use one of the six supported locales */ @Deprecated MX,
    /** Sweden — no data, throws. @deprecated use one of the six supported locales */ @Deprecated SE,
    /** Denmark — no data, throws. @deprecated use one of the six supported locales */ @Deprecated DK,
    /** Norway — no data, throws. @deprecated use one of the six supported locales */ @Deprecated NO,
    /** Finland — no data, throws. @deprecated use one of the six supported locales */ @Deprecated FI,
    /** Argentina — no data, throws. @deprecated use one of the six supported locales */ @Deprecated AR,
    /** Chile — no data, throws. @deprecated use one of the six supported locales */ @Deprecated CL,
    /** Colombia — no data, throws. @deprecated use one of the six supported locales */ @Deprecated CO,
    /** South Africa — no data, throws. @deprecated use one of the six supported locales */ @Deprecated ZA,
    /** Singapore — no data, throws. @deprecated use one of the six supported locales */ @Deprecated SG,
    /** Malaysia — no data, throws. @deprecated use one of the six supported locales */ @Deprecated MY,
    /** Thailand — no data, throws. @deprecated use one of the six supported locales */ @Deprecated TH,
    /** Egypt — no data, throws. @deprecated use one of the six supported locales */ @Deprecated EG,
    /** Israel — no data, throws. @deprecated use one of the six supported locales */ @Deprecated IL,
    /** Romania — no data, throws. @deprecated use one of the six supported locales */ @Deprecated RO,
    /** Croatia — no data, throws. @deprecated use one of the six supported locales */ @Deprecated HR,
    /** Bulgaria — no data, throws. @deprecated use one of the six supported locales */ @Deprecated BG,
    /** Lithuania — no data, throws. @deprecated use one of the six supported locales */ @Deprecated LT,
    /** Estonia — no data, throws. @deprecated use one of the six supported locales */ @Deprecated EE,
    /** New Zealand — no data, throws. @deprecated use one of the six supported locales */ @Deprecated NZ,
    /** Pakistan — no data, throws. @deprecated use one of the six supported locales */ @Deprecated PK;

    /**
     * Returns the locale code string as used by generators (e.g. {@code "TR"}, {@code "US"}).
     *
     * @return the two-letter locale code
     */
    public String code() {
        return this.name();
    }

    /**
     * Parses a locale string to the corresponding enum constant, case-insensitive.
     * {@code null} or blank gives {@link #US}; an unknown value throws InvalidParameterException.
     *
     * @param locale a locale string such as {@code "TR"}, {@code "de"}, {@code "GB"}
     * @return the matching enum constant, or {@link #US} as the default
     */
    public static MockJutsuLocale of(String locale) {
        if (locale == null || locale.isBlank()) return US;
        String code = locale.trim().toUpperCase(java.util.Locale.ROOT);
        if ("UK".equals(code)) return GB;
        try {
            return valueOf(code);
        } catch (IllegalArgumentException e) {
            throw new io.github.altansayan.mockjutsu.InvalidParameterException("Unknown locale '" + locale + "'");
        }
    }
}
