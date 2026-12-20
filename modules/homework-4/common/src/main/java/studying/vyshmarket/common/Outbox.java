package studying.vyshmarket.common;

import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public class Outbox {
    private final JdbcClient db;
    private final EventJson json;

    public Outbox(JdbcClient db, EventJson json) {
        this.db = db;
        this.json = json;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void add(UUID orderId, Object event) {
        db.sql("INSERT INTO outbox (order_id, payload) VALUES (:id, :payload)")
                .param("id", orderId)
                .param("payload", json.write(event))
                .update();
    }

    List<Entry> pending() {
        return db.sql("""
                SELECT order_id, payload FROM outbox
                WHERE published_at IS NULL
                ORDER BY created_at, order_id
                LIMIT 32
                """).query((row, i) -> new Entry(row.getObject("order_id", UUID.class), row.getString("payload")))
                .list();
    }

    void markPublished(UUID orderId) {
        db.sql("UPDATE outbox SET published_at = now() WHERE order_id = :id AND published_at IS NULL")
                .param("id", orderId)
                .update();
    }

    record Entry(UUID orderId, String payload) { }
}
