package studying.vyshmarket.common;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.ImmediateRequeueAmqpException;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@Import({EventJson.class, Outbox.class, OutboxRelay.class, InputErrors.class})
public class MessagingConfiguration {
    public static final String REQUESTS = "payment.requested";
    public static final String RESULTS = "payment.completed";

    @Bean
    Declarables paymentQueues() {
        return new Declarables(
                queue(REQUESTS), QueueBuilder.durable(REQUESTS + ".dead").build(),
                queue(RESULTS), QueueBuilder.durable(RESULTS + ".dead").build());
    }

    @Bean
    MessageRecoverer rejectedDelivery() {
        return (message, cause) -> {
            for (Throwable error = cause; error != null; error = error.getCause()) {
                if (error instanceof AmqpRejectAndDontRequeueException rejected) {
                    throw rejected;
                }
            }
            throw new ImmediateRequeueAmqpException("Delivery retries exhausted; requeue the message", cause);
        };
    }

    private Queue queue(String name) {
        return QueueBuilder.durable(name)
                .deadLetterExchange("")
                .deadLetterRoutingKey(name + ".dead")
                .build();
    }
}
