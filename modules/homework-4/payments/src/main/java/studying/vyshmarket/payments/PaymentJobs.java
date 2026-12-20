package studying.vyshmarket.payments;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import studying.vyshmarket.common.EventJson;
import studying.vyshmarket.common.MessagingConfiguration;
import studying.vyshmarket.common.PaymentRequested;

@Component
public class PaymentJobs {
    private static final Logger LOG = LoggerFactory.getLogger(PaymentJobs.class);
    private final PaymentInbox inbox;
    private final PaymentProcessor processor;
    private final EventJson json;

    public PaymentJobs(PaymentInbox inbox, PaymentProcessor processor, EventJson json) {
        this.inbox = inbox;
        this.processor = processor;
        this.json = json;
    }

    @RabbitListener(queues = MessagingConfiguration.REQUESTS)
    public void receive(Message message) {
        inbox.save(json.read(message, PaymentRequested.class));
    }

    @Scheduled(fixedDelay = 300)
    public void processInbox() {
        for (int i = 0; i < 32; i++) {
            try {
                if (!processor.processNext()) {
                    return;
                }
            } catch (PaymentProcessor.FailedPayment failure) {
                LOG.warn("Payment for {} will be retried", failure.orderId, failure.getCause());
                inbox.retryLater(failure.orderId);
            }
        }
    }
}
