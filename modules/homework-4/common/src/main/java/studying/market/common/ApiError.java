package studying.market.common;

/** Public error response without internal details. */
public record ApiError(String code, String message) { }
