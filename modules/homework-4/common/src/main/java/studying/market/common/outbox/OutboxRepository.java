package studying.market.common.outbox;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Durable local outbox; each service owns its own table. */
public class OutboxRepository {
    private final JdbcTemplate db;

    public OutboxRepository(JdbcTemplate db) { this.db = db; }

    /** Writes the event only as part of the existing business transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void append(UUID id, String topic, UUID key, String payload) {
        db.update("INSERT INTO outbox_events(event_id, topic, message_key, payload) VALUES (?, ?, ?, ?)",
                id, topic, key.toString(), payload);
    }

    /** Atomically claims one due row. No database lock is held during the Kafka call. */
    public Optional<OutboxJob> claim() {
        UUID token = UUID.randomUUID();
        return db.query("""
                WITH candidate AS (
                    SELECT event_id FROM outbox_events
                    WHERE published_at IS NULL AND next_attempt_at <= now()
                      AND (locked_until IS NULL OR locked_until <= now())
                    ORDER BY created_at, event_id LIMIT 1 FOR UPDATE SKIP LOCKED
                )
                UPDATE outbox_events o SET lock_token = ?, locked_until = now() + interval '60 seconds'
                FROM candidate c WHERE o.event_id = c.event_id
                RETURNING o.event_id, o.topic, o.message_key, o.payload, o.lock_token
                """, (rs, row) -> new OutboxJob(rs.getObject("event_id", UUID.class),
                        rs.getString("topic"), rs.getString("message_key"), rs.getString("payload"),
                        rs.getObject("lock_token", UUID.class)), token).stream().findFirst();
    }

    /** Marks a confirmed publish; stale workers cannot overwrite a newer claim. */
    public void sent(OutboxJob job) {
        db.update("""
                UPDATE outbox_events SET published_at=now(), lock_token=NULL, locked_until=NULL
                WHERE event_id=? AND lock_token=? AND published_at IS NULL
                """, job.eventId(), job.lockToken());
    }

    /** Releases a failed claim and schedules a later retry. */
    public void retry(OutboxJob job) {
        db.update("""
                UPDATE outbox_events SET next_attempt_at=now()+interval '2 seconds',
                    lock_token=NULL, locked_until=NULL
                WHERE event_id=? AND lock_token=? AND published_at IS NULL
                """, job.eventId(), job.lockToken());
    }
}
