package studying.market.orders;

/** Order lifecycle; only NEW may transition to a terminal state. */
public enum OrderStatus { NEW, FINISHED, CANCELLED }
