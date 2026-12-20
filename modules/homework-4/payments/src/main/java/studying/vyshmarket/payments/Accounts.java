package studying.vyshmarket.payments;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import studying.vyshmarket.common.Inputs;

@Repository
public class Accounts {
    private final JdbcClient db;

    public Accounts(JdbcClient db) {
        this.db = db;
    }

    public Optional<BigDecimal> create(String userId) {
        return db.sql("""
                INSERT INTO accounts (user_id) VALUES (:user)
                ON CONFLICT (user_id) DO NOTHING RETURNING balance
                """).param("user", userId).query(BigDecimal.class).optional();
    }

    public Optional<BigDecimal> balance(String userId) {
        return db.sql("SELECT balance FROM accounts WHERE user_id = :user")
                .param("user", userId).query(BigDecimal.class).optional();
    }

    @Transactional
    public Optional<BigDecimal> topUp(String userId, BigDecimal amount) {
        Optional<BigDecimal> balance = db.sql("SELECT balance FROM accounts WHERE user_id = :user FOR UPDATE")
                .param("user", userId).query(BigDecimal.class).optional();
        if (balance.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal updated = balance.get().add(amount);
        if (updated.compareTo(Inputs.MAX_MONEY) > 0) {
            throw new BalanceLimitExceeded();
        }
        db.sql("UPDATE accounts SET balance = :balance WHERE user_id = :user")
                .param("user", userId)
                .param("balance", updated)
                .update();
        return Optional.of(updated);
    }

    public boolean debit(String userId, BigDecimal amount) {
        return db.sql("""
                UPDATE accounts SET balance = balance - :amount
                WHERE user_id = :user AND balance >= :amount
                """).param("user", userId).param("amount", amount).update() == 1;
    }

    static class BalanceLimitExceeded extends RuntimeException { }
}
