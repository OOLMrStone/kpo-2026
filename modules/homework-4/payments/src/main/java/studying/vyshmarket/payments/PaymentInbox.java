package studying.vyshmarket.payments;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import studying.vyshmarket.common.PaymentRequested;

@Repository
public class PaymentInbox {
    private final JdbcClient db;

    public PaymentInbox(JdbcClient db) {
        this.db = db;
    }

    public void save(PaymentRequested request) {
        db.sql("""
                INSERT INTO payment_inbox (order_id, user_id, amount)
                VALUES (:id, :user, :amount)
                ON CONFLICT (order_id) DO NOTHING
                """)
                .param("id", request.orderId())
                .param("user", request.userId())
                .param("amount", request.amount())
                .update();
    }

    public Optional<PaymentRequested> claimNext() {
        return db.sql("""
                SELECT order_id, user_id, amount FROM payment_inbox
                WHERE processed_at IS NULL AND next_attempt_at <= now()
                ORDER BY next_attempt_at, received_at, order_id
                LIMIT 1 FOR UPDATE SKIP LOCKED
                """).query((row, i) -> new PaymentRequested(
                row.getObject("order_id", UUID.class),
                row.getString("user_id"),
                row.getBigDecimal("amount"))).optional();
    }

    public void markProcessed(UUID orderId) {
        db.sql("UPDATE payment_inbox SET processed_at = now() WHERE order_id = :id")
                .param("id", orderId)
                .update();
    }

    public void retryLater(UUID orderId) {
        db.sql("""
                UPDATE payment_inbox SET next_attempt_at = now() + interval '5 seconds'
                WHERE order_id = :id AND processed_at IS NULL
                """).param("id", orderId).update();
    }
}
