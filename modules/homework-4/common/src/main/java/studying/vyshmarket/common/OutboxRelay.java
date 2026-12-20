package studying.vyshmarket.common;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;

public class OutboxRelay {
    private static final Logger LOG = LoggerFactory.getLogger(OutboxRelay.class);

    private final Outbox outbox;
    private final RabbitTemplate rabbit;
    private final String queue;

    public OutboxRelay(Outbox outbox, RabbitTemplate rabbit, @Value("${market.outbox.queue}") String queue) {
        this.outbox = outbox;
        this.rabbit = rabbit;
        this.queue = queue;
    }

    @Scheduled(fixedDelay = 500)
    public void publishPending() {
        List<Publication> sent = new ArrayList<>();
        for (Outbox.Entry entry : outbox.pending()) {
            try {
                sent.add(new Publication(entry.orderId(), send(entry)));
            } catch (AmqpException error) {
                logFailure(entry.orderId(), error);
                break;
            }
        }

        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        for (Publication publication : sent) {
            try {
                waitForConfirmation(publication.confirmation(), deadline);
                outbox.markPublished(publication.orderId());
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
                return;
            } catch (AmqpException | ExecutionException | TimeoutException error) {
                logFailure(publication.orderId(), error);
            }
        }
    }

    private CorrelationData send(Outbox.Entry entry) {
        Message message = MessageBuilder.withBody(entry.payload().getBytes(StandardCharsets.UTF_8))
                .setContentType("application/json")
                .setContentEncoding("UTF-8")
                .setMessageId(entry.orderId().toString())
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        var confirmation = new CorrelationData(UUID.randomUUID().toString());
        rabbit.send("", queue, message, confirmation);
        return confirmation;
    }

    private void waitForConfirmation(CorrelationData confirmation, long deadline)
            throws InterruptedException, ExecutionException, TimeoutException {
        long remaining = Math.max(0, deadline - System.nanoTime());
        var result = confirmation.getFuture().get(remaining, TimeUnit.NANOSECONDS);
        if (!result.ack() || confirmation.getReturned() != null) {
            throw new AmqpException("Broker did not accept the message for " + queue);
        }
    }

    private void logFailure(UUID orderId, Exception error) {
        LOG.warn("Cannot publish {} for {}: {}", queue, orderId, error.toString());
    }

    private record Publication(UUID orderId, CorrelationData confirmation) { }
}
