
package com.ecommerce.orderservice.controller;

import com.ecommerce.orderservice.entity.Order;
import com.ecommerce.orderservice.entity.OrderStatus;
import com.ecommerce.orderservice.dto.OrderRequest;
import com.ecommerce.orderservice.service.OrderService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    // Constructor injection
    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    // 1. Place a single order
    @PostMapping
    public ResponseEntity<Order> placeOrder(
            @Valid @RequestBody Order order) {

        return new ResponseEntity<>(
                orderService.placeOrder(order),
                HttpStatus.CREATED);
    }

    @PostMapping("/checkout")
    public ResponseEntity<Order> checkout(
            @Valid @RequestBody OrderRequest request) {
        return new ResponseEntity<>(
                orderService.placeCheckoutOrder(request),
                HttpStatus.CREATED);
    }

    @PostMapping("/{id}/reconcile-payment")
    public ResponseEntity<Order> reconcilePayment(
            @PathVariable @Positive Long id) {
        return ResponseEntity.ok(orderService.reconcilePayment(id));
    }

    @PostMapping("/{id}/retry-stock-reservation")
    public ResponseEntity<Order> retryStockReservation(
            @PathVariable @Positive Long id) {
        return ResponseEntity.ok(orderService.retryStockReservation(id));
    }

    @PostMapping("/{id}/retry-stock-compensation")
    public ResponseEntity<Order> retryStockCompensation(
            @PathVariable @Positive Long id) {
        return ResponseEntity.ok(orderService.retryStockCompensation(id));
    }

    // 2. Place multiple orders
    @PostMapping("/bulk")
    public ResponseEntity<List<Order>> placeOrders(
            @RequestBody @NotEmpty
            List<@NotNull @Valid Order> orders) {

        return new ResponseEntity<>(
                orderService.placeOrders(orders),
                HttpStatus.CREATED);
    }

    // 3. Get all orders
    @GetMapping
    public ResponseEntity<List<Order>> getAllOrders() {

        return ResponseEntity.ok(
                orderService.getAllOrders());
    }

    // 4. Get order by ID
    @GetMapping("/{id}")
    public ResponseEntity<Order> getOrderById(
            @PathVariable @Positive Long id) {

        return ResponseEntity.ok(
                orderService.getOrderById(id));
    }

    // 5. Get orders by user ID
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Order>> getOrdersByUserId(
            @PathVariable @Positive Long userId) {

        return ResponseEntity.ok(
                orderService.getOrdersByUserId(userId));
    }

    // 6. Get orders by product ID
    @GetMapping("/product/{productId}")
    public ResponseEntity<List<Order>> getOrdersByProductId(
            @PathVariable @Positive Long productId) {

        return ResponseEntity.ok(
                orderService.getOrdersByProductId(productId));
    }

    // 7. Get orders by status
    @GetMapping("/status/{status}")
    public ResponseEntity<List<Order>> getOrdersByStatus(
            @PathVariable OrderStatus status) {

        return ResponseEntity.ok(
                orderService.getOrdersByStatus(status));
    }

    // 8. Update order status
    @PutMapping("/{id}/status")
    public ResponseEntity<Order> updateOrderStatus(
            @PathVariable @Positive Long id,
            @Valid @RequestBody StatusUpdateRequest request) {

        return ResponseEntity.ok(
                orderService.updateOrderStatus(
                        id, request.status()));
    }

    // 9. Cancel an order
    @PutMapping("/{id}/cancel")
    public ResponseEntity<Order> cancelOrder(
            @PathVariable @Positive Long id) {

        return ResponseEntity.ok(
                orderService.cancelOrder(id));
    }

    // Request model for updating order status
    public record StatusUpdateRequest(

            @NotNull(message = "Order status is required")
            OrderStatus status

    ) {
    }
}