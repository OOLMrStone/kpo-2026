package studying.vyshmarket.orders;

import java.math.BigDecimal;
import java.util.UUID;

public record Order(UUID id, String userId, BigDecimal amount, String description, Status status) {
    public enum Status {
        NEW, FINISHED, CANCELLED
    }
}
