package studying.market.orders;

import java.math.BigDecimal;
import org.springframework.web.util.UriComponentsBuilder;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import studying.market.common.events.PaymentFailure;
import java.time.Instant;

/** Public order API. The user_id is supplied by the calling infrastructure. */
@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orders;

    public OrderController(OrderService orders) { this.orders = orders; }

    /** Request to create a new order. */
    public record CreateOrderRequest(BigDecimal amount, String description) { }

    /** Public order representation with the user_id required by the task. */
    public record OrderResponse(UUID id, String user_id, BigDecimal amount, String description,
                                OrderStatus status, PaymentFailure failureReason, Instant createdAt) {
        static OrderResponse from(Order order) {
            return new OrderResponse(order.id(), order.userId(), order.amount(), order.description(),
                    order.status(), order.failureReason(), order.createdAt());
        }
    }

    /** Creates a NEW order; payment is performed asynchronously. */
    @PostMapping
    public ResponseEntity<OrderResponse> create(@RequestParam("user_id") String user,
                                                @RequestBody CreateOrderRequest request) {
        Order result = orders.create(user, request.amount(), request.description());
        return ResponseEntity.created(UriComponentsBuilder.fromPath("/api/orders/{id}")
                        .queryParam("user_id", "{user}").encode().buildAndExpand(result.id(), user).toUri())
                .body(OrderResponse.from(result));
    }

    /** Lists all orders of the specified user. */
    @GetMapping
    public List<OrderResponse> list(@RequestParam("user_id") String user) {
        return orders.list(user).stream().map(OrderResponse::from).toList();
    }

    /** Reads a single owned order including its payment status. */
    @GetMapping("/{id}")
    public OrderResponse get(@RequestParam("user_id") String user, @PathVariable("id") UUID id) {
        return OrderResponse.from(orders.get(user, id));
    }
}
