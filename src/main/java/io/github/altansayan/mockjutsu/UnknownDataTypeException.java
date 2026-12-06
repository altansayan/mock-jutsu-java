package io.github.altansayan.mockjutsu;

/**
 * The requested data type does not exist.
 *
 * @since 1.1.0
 */
public class UnknownDataTypeException extends MockJutsuException {
    private static final long serialVersionUID = 1L;

    /** @param message description of the unknown type */
    public UnknownDataTypeException(String message) { super(message); }
}
