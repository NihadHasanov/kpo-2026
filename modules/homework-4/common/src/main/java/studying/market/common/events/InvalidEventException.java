package studying.market.common.events;

/** A malformed or conflicting message that must be quarantined, not retried forever. */
public class InvalidEventException extends RuntimeException {
    public InvalidEventException(String message) { super(message); }
    public InvalidEventException(String message, Throwable cause) { super(message, cause); }
}
