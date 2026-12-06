package io.github.altansayan.mockjutsu;

/**
 * A locale, qualifier or parameter value is not supported for this data type.
 *
 * @since 1.1.0
 */
public class InvalidParameterException extends MockJutsuException {
    private static final long serialVersionUID = 1L;

    /** @param message description listing the allowed values */
    public InvalidParameterException(String message) { super(message); }
}
