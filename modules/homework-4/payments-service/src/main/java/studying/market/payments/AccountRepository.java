package studying.market.payments;

import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Owns the SQL operations for user balances. */
@Repository
public class AccountRepository {
    private final JdbcTemplate db;

    public AccountRepository(JdbcTemplate db) { this.db = db; }

    /** Returns zero on duplicate user_id. */
    public int create(String user) {
        return db.update("INSERT INTO accounts(user_id) VALUES (?) ON CONFLICT DO NOTHING", user);
    }

    /** Returns a committed snapshot for a synchronous balance request. */
    public Optional<Account> find(String user) {
        return db.query("SELECT user_id,balance FROM accounts WHERE user_id=?",
                (rs, row) -> new Account(rs.getString(1), rs.getBigDecimal(2)), user).stream().findFirst();
    }

    /** Locks the account row until the current transaction commits or rolls back. */
    public Optional<Account> lock(String user) {
        return db.query("SELECT user_id,balance FROM accounts WHERE user_id=? FOR UPDATE",
                (rs, row) -> new Account(rs.getString(1), rs.getBigDecimal(2)), user).stream().findFirst();
    }

    /** Writes a balance calculated under the same row lock. */
    public void setBalance(String user, BigDecimal balance) {
        if (db.update("UPDATE accounts SET balance=? WHERE user_id=?", balance, user) != 1) {
            throw new IllegalStateException("Locked account disappeared");
        }
    }
}
