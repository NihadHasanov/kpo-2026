package studying.market.payments;

import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import studying.market.common.ApiException;
import studying.market.common.Inputs;
import studying.market.common.Money;

/** Synchronous account use cases. Top-ups share the same lock as payment debits. */
@Service
public class AccountService {
    private final AccountRepository accounts;

    public AccountService(AccountRepository accounts) { this.accounts = accounts; }

    /** Creates exactly one account per user, with a zero balance. */
    @Transactional
    public Account create(String user) {
        user = Inputs.userId(user);
        if (accounts.create(user) != 1) {
            throw new ApiException(409, "ACCOUNT_EXISTS", "Account already exists");
        }
        return new Account(user, BigDecimal.ZERO);
    }

    /** Increases the balance atomically under the account row lock. */
    @Transactional
    public Account topUp(String user, BigDecimal amount) {
        user = Inputs.userId(user);
        amount = Money.positive(amount);
        Account account = accounts.lock(user).orElseThrow(AccountService::notFound);
        BigDecimal balance = Money.add(account.balance(), amount);
        accounts.setBalance(user, balance);
        return new Account(user, balance);
    }

    /** Reads the current account balance. */
    @Transactional(readOnly = true)
    public Account get(String user) {
        return accounts.find(Inputs.userId(user)).orElseThrow(AccountService::notFound);
    }

    private static ApiException notFound() {
        return new ApiException(404, "ACCOUNT_NOT_FOUND", "Account not found");
    }
}
