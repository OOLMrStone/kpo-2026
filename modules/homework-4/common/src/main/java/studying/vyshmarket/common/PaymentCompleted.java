package studying.vyshmarket.common;

import java.util.Objects;
import java.util.UUID;

public record PaymentCompleted(UUID orderId, Outcome outcome) {
    public PaymentCompleted {
        Objects.requireNonNull(orderId, "orderId is required");
        Objects.requireNonNull(outcome, "outcome is required");
    }

    public enum Outcome {
        PAID, DECLINED
    }
}
