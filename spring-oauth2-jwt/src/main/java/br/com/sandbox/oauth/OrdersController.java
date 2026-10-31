package br.com.sandbox.oauth;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrdersController {
    private final List<Order> orders = new CopyOnWriteArrayList<>();

    @GetMapping("/orders")
    List<Order> list() { return List.copyOf(orders); }

    @PostMapping("/orders")
    Order create(@RequestBody Order order) {
        orders.add(order);
        return order;
    }

    record Order(String item) { }
}
