package studying.vyshmarket.orders;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import studying.vyshmarket.common.EventJson;
import studying.vyshmarket.common.MessagingConfiguration;
import studying.vyshmarket.common.PaymentCompleted;

@Component
public class PaymentResultListener {
    private final OrderService orders;
    private final EventJson json;

    public PaymentResultListener(OrderService orders, EventJson json) {
        this.orders = orders;
        this.json = json;
    }

    @RabbitListener(queues = MessagingConfiguration.RESULTS)
    public void receive(Message message) {
        orders.complete(json.read(message, PaymentCompleted.class));
    }
}
