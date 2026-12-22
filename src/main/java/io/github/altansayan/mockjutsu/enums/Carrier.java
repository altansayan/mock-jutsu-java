package io.github.altansayan.mockjutsu.enums;

/**
 * Shipping carrier selector for {@code tracking_number} type generation.
 *
 * <p>Usage:
 * <pre>{@code
 * import static io.github.altansayan.mockjutsu.enums.DataType.*;
 * import static io.github.altansayan.mockjutsu.enums.MockJutsuLocale.*;
 * import static io.github.altansayan.mockjutsu.enums.Carrier.*;
 *
 * String usps  = MockJutsu.generate(TRACKING_NUMBER, US, USPS);
 * String ups   = MockJutsu.generate(TRACKING_NUMBER, US, UPS);
 * String fedex = MockJutsu.generate(TRACKING_NUMBER, US, FEDEX);
 *
 * // Fluent builder
 * String track = MockJutsu.trackingNumber().carrier(UPS).generate();
 * }</pre>
 *
 * @since 1.0.0
 */
public enum Carrier {

    /**
     * United States Postal Service — 22-digit IMpb format with Luhn check digit.
     * Conforms to USPS Publication 97, Appendix F.
     */
    USPS("usps"),

    /**
     * United Parcel Service — 18-character format starting with {@code "1Z"}.
     */
    UPS("ups"),

    /**
     * FedEx — 12-digit or 15-digit tracking number.
     */
    FEDEX("fedex"),

    /** DHL — JD + 9 digits. */
    DHL("dhl");

    private final String key;

    Carrier(String key) { this.key = key; }

    /**
     * Returns the carrier key forwarded to the generator (e.g. {@code "usps"}, {@code "fedex"}).
     *
     * @return the lowercase carrier key
     */
    public String key() { return key; }

    /**
     * Parses a carrier name string to the corresponding enum constant, case-insensitive.
     * {@code null} or blank gives {@link #USPS}; an unknown value throws InvalidParameterException.
     *
     * @param carrier a carrier name (e.g. {@code "usps"}, {@code "UPS"}, {@code "fedex"})
     * @return the matching constant, or {@link #USPS} as the default
     */
    public static Carrier of(String value) {
        if (value == null || value.isBlank()) return USPS;
        for (Carrier v : values()) {
            if (v.key.equalsIgnoreCase(value.trim()) || v.name().equalsIgnoreCase(value.trim())) return v;
        }
        throw new io.github.altansayan.mockjutsu.InvalidParameterException("Unknown carrier '" + value + "'. Supported: " + java.util.Arrays.toString(values()));
    }
}
