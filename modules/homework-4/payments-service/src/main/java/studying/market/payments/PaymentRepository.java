package studying.market.payments;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import studying.market.common.events.InvalidEventException;
import studying.market.common.events.PaymentCompleted;
import studying.market.common.events.PaymentRequested;

/** Transactional inbox and immutable per-order payment outcome. */
@Repository
public class PaymentRepository {
    private final JdbcTemplate db;

    public PaymentRepository(JdbcTemplate db) { this.db = db; }

    /** Registers an event ID once; rejects conflicting reuse of the ID. */
    public boolean register(PaymentRequested event) {
        int inserted = db.update("""
                INSERT INTO inbox_events(event_id,order_id,user_id,amount) VALUES (?,?,?,?)
                ON CONFLICT (event_id) DO NOTHING
                """, event.eventId(), event.orderId(), event.userId(), event.amount());
        if (inserted == 1) { return true; }
        Boolean matches = db.queryForObject("""
                SELECT order_id=? AND user_id=? AND amount=? FROM inbox_events WHERE event_id=?
                """, Boolean.class, event.orderId(), event.userId(), event.amount(), event.eventId());
        if (!Boolean.TRUE.equals(matches)) { throw new InvalidEventException("Conflicting event ID"); }
        return false;
    }

    /** Claims an order for payment once, even if a duplicate has a different event ID. */
    public boolean begin(PaymentRequested event) {
        int inserted = db.update("""
                INSERT INTO payment_operations(order_id,user_id,amount,status) VALUES (?,?,?,'PROCESSING')
                ON CONFLICT (order_id) DO NOTHING
                """, event.orderId(), event.userId(), event.amount());
        if (inserted == 1) { return true; }
        Boolean matches = db.queryForObject("""
                SELECT user_id=? AND amount=? AND status<>'PROCESSING'
                FROM payment_operations WHERE order_id=?
                """, Boolean.class, event.userId(), event.amount(), event.orderId());
        if (!Boolean.TRUE.equals(matches)) { throw new InvalidEventException("Conflicting payment for order"); }
        return false;
    }

    /** Persists the terminal outcome before the same transaction creates the outbox event. */
    public void complete(PaymentCompleted event) {
        int changed = db.update("""
                UPDATE payment_operations SET status=?, failure_reason=?
                WHERE order_id=? AND status='PROCESSING'
                """, event.status().name(), event.reason() == null ? null : event.reason().name(), event.orderId());
        if (changed != 1) { throw new IllegalStateException("Payment was not claimed"); }
    }
}
