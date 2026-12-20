package studying.market.payments;

import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import studying.market.common.events.PaymentCompleted;
import studying.market.common.events.PaymentFailure;
import studying.market.common.events.PaymentRequested;
import studying.market.common.events.PaymentStatus;
import studying.market.common.events.Topics;
import studying.market.common.outbox.OutboxRepository;
import tools.jackson.databind.json.JsonMapper;

/** Executes the exactly-once business effect of an at-least-once payment request. */
@Service
public class PaymentService {
    private final PaymentRepository payments;
    private final AccountRepository accounts;
    private final OutboxRepository outbox;
    private final JsonMapper json;

    public PaymentService(PaymentRepository payments, AccountRepository accounts,
                          OutboxRepository outbox, JsonMapper json) {
        this.payments = payments;
        this.accounts = accounts;
        this.outbox = outbox;
        this.json = json;
    }

    /** Commits inbox, debit/outcome and outbox together; a technical failure rolls back everything. */
    @Transactional
    public void accept(PaymentRequested event) {
        if (!payments.register(event) || !payments.begin(event)) { return; }
        PaymentFailure reason = debit(event.userId(), event.amount());
        var result = new PaymentCompleted(UUID.randomUUID(), event.orderId(), event.userId(), event.amount(),
                reason == null ? PaymentStatus.FINISHED : PaymentStatus.CANCELLED, reason);
        payments.complete(result);
        outbox.append(result.eventId(), Topics.PAYMENT_COMPLETED, event.orderId(), json.writeValueAsString(result));
    }

    private PaymentFailure debit(String user, BigDecimal amount) {
        var account = accounts.lock(user);
        if (account.isEmpty()) { return PaymentFailure.ACCOUNT_NOT_FOUND; }
        BigDecimal balance = account.get().balance();
        if (balance.compareTo(amount) < 0) { return PaymentFailure.INSUFFICIENT_FUNDS; }
        accounts.setBalance(user, balance.subtract(amount));
        return null;
    }
}
