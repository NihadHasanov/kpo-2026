package studying.market.orders;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import studying.market.common.events.PaymentCompleted;
import studying.market.common.events.PaymentFailure;

/** SQL access to the private orders database. */
@Repository
public class OrderRepository {
    private final JdbcTemplate db;

    public OrderRepository(JdbcTemplate db) { this.db = db; }

    /** Inserts a new order and returns its persisted snapshot. */
    public Order insert(UUID id, String user, BigDecimal amount, String description) {
        return db.queryForObject("""
                INSERT INTO orders(id,user_id,amount,description,status)
                VALUES (?,?,?,?,'NEW') RETURNING *
                """, this::map, id, user, amount, description);
    }

    /** Lists orders belonging only to the requesting user. */
    public List<Order> findAll(String user) {
        return db.query("SELECT * FROM orders WHERE user_id=? ORDER BY created_at,id", this::map, user);
    }

    /** Reads one order with an ownership check. */
    public Optional<Order> find(String user, UUID id) {
        return db.query("SELECT * FROM orders WHERE user_id=? AND id=?", this::map, user, id)
                .stream().findFirst();
    }

    /** Applies a result only while the matching order is NEW. */
    public int complete(PaymentCompleted event) {
        return db.update("""
                UPDATE orders SET status=?, failure_reason=?
                WHERE id=? AND user_id=? AND amount=? AND status='NEW'
                """, event.status().name(), event.reason() == null ? null : event.reason().name(),
                event.orderId(), event.userId(), event.amount());
    }

    private Order map(ResultSet rs, int row) throws SQLException {
        String reason = rs.getString("failure_reason");
        return new Order(rs.getObject("id", UUID.class), rs.getString("user_id"),
                rs.getBigDecimal("amount"), rs.getString("description"), OrderStatus.valueOf(rs.getString("status")),
                reason == null ? null : PaymentFailure.valueOf(reason), rs.getTimestamp("created_at").toInstant());
    }
}
