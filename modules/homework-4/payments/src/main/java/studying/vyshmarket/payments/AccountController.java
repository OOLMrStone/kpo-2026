package studying.vyshmarket.payments;

import java.math.BigDecimal;
import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import studying.vyshmarket.common.Inputs;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {
    private final Accounts accounts;

    public AccountController(Accounts accounts) {
        this.accounts = accounts;
    }

    @PostMapping
    public ResponseEntity<Balance> create(@RequestHeader(Inputs.USER_HEADER) String userId) {
        String owner = Inputs.userId(userId);
        BigDecimal balance = accounts.create(owner)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Account already exists"));
        return ResponseEntity.created(URI.create("/api/accounts/balance")).body(new Balance(owner, balance));
    }

    @PostMapping("/top-up")
    public Balance topUp(@RequestHeader(Inputs.USER_HEADER) String userId, @RequestBody TopUp body) {
        String owner = Inputs.userId(userId);
        var balance = accounts.topUp(owner, Inputs.amount(body.amount())).orElseThrow(this::accountNotFound);
        return new Balance(owner, balance);
    }

    @GetMapping("/balance")
    public Balance balance(@RequestHeader(Inputs.USER_HEADER) String userId) {
        String owner = Inputs.userId(userId);
        return new Balance(owner, accounts.balance(owner).orElseThrow(this::accountNotFound));
    }

    @ExceptionHandler(Accounts.BalanceLimitExceeded.class)
    public ProblemDetail balanceLimit() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Balance limit exceeded");
    }

    private ResponseStatusException accountNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
    }

    public record TopUp(BigDecimal amount) { }
    public record Balance(String userId, BigDecimal balance) { }
}
