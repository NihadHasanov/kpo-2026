package studying.market.payments;

import java.math.BigDecimal;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Synchronous public account API. */
@RestController
@RequestMapping("/api/accounts")
public class AccountController {
    private final AccountService accounts;

    public AccountController(AccountService accounts) { this.accounts = accounts; }

    /** Positive amount in rubles. */
    public record TopUpRequest(BigDecimal amount) { }

    /** API representation of an account. */
    public record AccountResponse(String user_id, BigDecimal balance) {
        static AccountResponse from(Account account) {
            return new AccountResponse(account.userId(), account.balance());
        }
    }

    /** Creates a new zero-balance account. */
    @PostMapping
    public ResponseEntity<AccountResponse> create(@RequestParam("user_id") String user) {
        return ResponseEntity.status(201).body(AccountResponse.from(accounts.create(user)));
    }

    /** Credits the account and returns the committed balance. */
    @PostMapping("/top-up")
    public AccountResponse topUp(@RequestParam("user_id") String user, @RequestBody TopUpRequest request) {
        return AccountResponse.from(accounts.topUp(user, request.amount()));
    }

    /** Returns the balance of the specified account. */
    @GetMapping("/balance")
    public AccountResponse balance(@RequestParam("user_id") String user) {
        return AccountResponse.from(accounts.get(user));
    }
}
