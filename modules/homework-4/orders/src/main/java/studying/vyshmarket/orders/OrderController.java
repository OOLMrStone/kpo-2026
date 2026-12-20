package studying.vyshmarket.orders;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import studying.vyshmarket.common.Inputs;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;

    public OrderController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping
    public ResponseEntity<Order> create(@RequestHeader(Inputs.USER_HEADER) String userId,
                                        @RequestBody NewOrder body) {
        Order order = orders.create(userId, body.amount(), body.description());
        return ResponseEntity.created(URI.create("/api/orders/" + order.id())).body(order);
    }

    @GetMapping
    public List<Order> list(@RequestHeader(Inputs.USER_HEADER) String userId) {
        return orders.findAll(Inputs.userId(userId));
    }

    @GetMapping("/{id}")
    public Order find(@RequestHeader(Inputs.USER_HEADER) String userId, @PathVariable UUID id) {
        return orders.find(Inputs.userId(userId), id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    public record NewOrder(BigDecimal amount, String description) { }
}
