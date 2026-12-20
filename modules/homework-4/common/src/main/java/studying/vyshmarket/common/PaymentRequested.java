package studying.vyshmarket.common;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

public record PaymentRequested(UUID orderId, String userId, BigDecimal amount) {
    public PaymentRequested {
        Objects.requireNonNull(orderId, "orderId is required");
        userId = Inputs.userId(userId);
        amount = Inputs.amount(amount);
    }
}
