package studying.vyshmarket.orders;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import studying.vyshmarket.common.Inputs;
import studying.vyshmarket.common.Outbox;
import studying.vyshmarket.common.PaymentCompleted;
import studying.vyshmarket.common.PaymentRequested;

@Service
public class OrderService {
    private static final RowMapper<Order> ORDER_ROW = (row, index) -> new Order(
            row.getObject("id", UUID.class),
            row.getString("user_id"),
            row.getBigDecimal("amount"),
            row.getString("description"),
            Order.Status.valueOf(row.getString("status")));

    private final JdbcClient db;
    private final Outbox outbox;

    public OrderService(JdbcClient db, Outbox outbox) {
        this.db = db;
        this.outbox = outbox;
    }

    @Transactional
    public Order create(String userId, BigDecimal amount, String description) {
        if (description == null || description.isBlank() || description.indexOf(0) >= 0
                || description.codePointCount(0, description.length()) > 500
                || !StandardCharsets.UTF_8.newEncoder().canEncode(description)) {
            throw new Inputs.Invalid("Description must be non-blank Unicode text of at most 500 characters");
        }

        var payment = new PaymentRequested(UUID.randomUUID(), userId, amount);
        db.sql("""
                INSERT INTO orders (id, user_id, amount, description, status)
                VALUES (:id, :user, :amount, :description, 'NEW')
                """)
                .param("id", payment.orderId())
                .param("user", payment.userId())
                .param("amount", payment.amount())
                .param("description", description)
                .update();
        outbox.add(payment.orderId(), payment);
        return new Order(payment.orderId(), userId, payment.amount(), description, Order.Status.NEW);
    }

    public List<Order> findAll(String userId) {
        return db.sql("""
                SELECT id, user_id, amount, description, status FROM orders
                WHERE user_id = :user
                ORDER BY created_at DESC, id DESC
                """).param("user", userId).query(ORDER_ROW).list();
    }

    public Optional<Order> find(String userId, UUID id) {
        return db.sql("""
                SELECT id, user_id, amount, description, status FROM orders
                WHERE id = :id AND user_id = :user
                """).param("id", id).param("user", userId).query(ORDER_ROW).optional();
    }

    public void complete(PaymentCompleted event) {
        Order.Status status = switch (event.outcome()) {
            case PAID -> Order.Status.FINISHED;
            case DECLINED -> Order.Status.CANCELLED;
        };
        db.sql("UPDATE orders SET status = :status WHERE id = :id AND status = 'NEW'")
                .param("status", status.name())
                .param("id", event.orderId())
                .update();
    }
}
