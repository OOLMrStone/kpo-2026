package studying.vyshmarket.common;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

public class EventJson {
    private final JsonMapper mapper;

    public EventJson(JsonMapper mapper) {
        this.mapper = mapper;
    }

    public String write(Object event) {
        return mapper.writeValueAsString(event);
    }

    public <T> T read(Message message, Class<T> type) {
        try {
            T event = mapper.readValue(message.getBody(), type);
            if (event != null) {
                return event;
            }
        } catch (JacksonException error) {
            throw new AmqpRejectAndDontRequeueException("Invalid " + type.getSimpleName() + " event", error);
        }
        throw new AmqpRejectAndDontRequeueException("Empty " + type.getSimpleName() + " event");
    }
}
