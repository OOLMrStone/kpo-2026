package studying.vyshmarket.payments;

import java.util.UUID;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import studying.vyshmarket.common.Outbox;
import studying.vyshmarket.common.PaymentCompleted;
import studying.vyshmarket.common.PaymentCompleted.Outcome;

@Service
public class PaymentProcessor {
    private final PaymentInbox inbox;
    private final Accounts accounts;
    private final Outbox outbox;

    public PaymentProcessor(PaymentInbox inbox, Accounts accounts, Outbox outbox) {
        this.inbox = inbox;
        this.accounts = accounts;
        this.outbox = outbox;
    }

    @Transactional
    public boolean processNext() {
        var next = inbox.claimNext();
        if (next.isEmpty()) {
            return false;
        }
        var request = next.get();
        try {
            boolean paid = accounts.debit(request.userId(), request.amount());
            outbox.add(request.orderId(), new PaymentCompleted(request.orderId(), paid ? Outcome.PAID : Outcome.DECLINED));
            inbox.markProcessed(request.orderId());
        } catch (DataAccessException failure) {
            throw new FailedPayment(request.orderId(), failure);
        }
        return true;
    }

    static final class FailedPayment extends RuntimeException {
        final UUID orderId;

        FailedPayment(UUID orderId, DataAccessException cause) {
            super(cause);
            this.orderId = orderId;
        }
    }
}
