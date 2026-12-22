package io.github.altansayan.mockjutsu;

/**
 * Base class for all mock-jutsu input errors.
 *
 * <p>Invalid input fails loudly instead of silently falling back to a default
 * (e.g. an unknown card network used to produce a Visa number). Extends
 * {@link IllegalArgumentException} so existing handlers keep working.
 *
 * @since 1.1.0
 */
public class MockJutsuException extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;

    /** @param message human-readable description, listing the allowed values where possible */
    public MockJutsuException(String message) { super(message); }
}
