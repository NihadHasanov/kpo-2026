package studying.market.common.events;

/** Versioned message topics shared by the two services. */
public final class Topics {
    public static final String PAYMENT_REQUESTED = "market.payment-requested.v1";
    public static final String PAYMENT_COMPLETED = "market.payment-completed.v1";
    private Topics() { }
}
