package br.com.sandbox.eventstore;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/orders")
class OrderController {
    private final OrderService orders;
    OrderController(OrderService orders) { this.orders = orders; }

    record CreateOrder(@NotBlank String description) {}
    record ChangeStatus(@NotNull Order.Status status) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Order create(@Valid @RequestBody CreateOrder request) { return orders.create(request.description()); }

    @GetMapping("/{id}")
    Order get(@PathVariable UUID id) { return orders.get(id); }

    @GetMapping("/{id}/events")
    List<Order.Event> history(@PathVariable UUID id) { return orders.history(id); }

    @PostMapping("/{id}/status")
    Order changeStatus(@PathVariable UUID id, @Valid @RequestBody ChangeStatus request) {
        return orders.changeStatus(id, request.status());
    }
}
