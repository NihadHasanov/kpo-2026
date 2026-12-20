package studying.market.common;

/** Shared validation of the public API and event contracts. */
public final class Inputs {
    private Inputs() { }

    /** Accepts a nonblank user identifier of at most 100 characters. */
    public static String userId(String value) {
        return required(value, 100, "user_id");
    }

    /** Validates a required text value. */
    public static String required(String value, int maxLength, String field) {
        if (value == null || value.isBlank() || value.length() > maxLength
                || value.indexOf(0) >= 0) {
            throw new IllegalArgumentException(field + " must be nonblank and at most " + maxLength + " characters");
        }
        return value;
    }
}
