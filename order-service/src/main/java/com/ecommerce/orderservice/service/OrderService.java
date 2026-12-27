
package com.ecommerce.orderservice.service;

import com.ecommerce.orderservice.client.PaymentClient;
import com.ecommerce.orderservice.client.ProductClient;
import com.ecommerce.orderservice.client.UserClient;
import com.ecommerce.orderservice.entity.Order;
import com.ecommerce.orderservice.entity.OrderStatus;
import com.ecommerce.orderservice.dto.OrderRequest;
import com.ecommerce.orderservice.dto.PaymentRequest;
import com.ecommerce.orderservice.dto.PaymentResponse;
import com.ecommerce.orderservice.dto.ProductResponse;
import com.ecommerce.orderservice.dto.StockReservationRequest;
import com.ecommerce.orderservice.dto.StockReservationResponse;
import com.ecommerce.orderservice.exception.OrderNotFoundException;
import com.ecommerce.orderservice.exception.InvalidOrderStatusException;
import com.ecommerce.orderservice.exception.OrderProcessingException;
import com.ecommerce.orderservice.repository.OrderRepository;
import com.ecommerce.orderservice.messaging.OrderStateWriter;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final UserClient userClient;
    private final ProductClient productClient;
    private final PaymentClient paymentClient;
    private final CircuitBreakerExecutor circuitBreakers;
    private final OrderStateWriter orderStateWriter;

    // Constructor injection
    public OrderService(OrderRepository orderRepository,
                        UserClient userClient,
                        ProductClient productClient,
                        PaymentClient paymentClient,
                        CircuitBreakerExecutor circuitBreakers,
                        OrderStateWriter orderStateWriter) {
        this.orderRepository = orderRepository;
        this.userClient = userClient;
        this.productClient = productClient;
        this.paymentClient = paymentClient;
        this.circuitBreakers = circuitBreakers;
        this.orderStateWriter = orderStateWriter;
    }

    public Order placeCheckoutOrder(OrderRequest request) {
        validatePaymentMethod(request.paymentMethod());
        validateUserExists(request.userId());
        BigDecimal unitPrice = getCatalogPrice(request.productId(), null);

        Order order = new Order(request.userId(), request.productId(),
                request.quantity(), unitPrice);
        order.setId(null);
        order.setStatus(OrderStatus.STOCK_RESERVATION_PENDING);
        order.setPaymentMethod(request.paymentMethod());
        order.setOrderDate(LocalDateTime.now());
        order.setTotalAmount(unitPrice
                .multiply(BigDecimal.valueOf(request.quantity())));
        order = orderStateWriter.saveAndFlush(order);

        String reservationId = reservationId(order.getId());
        try {
            StockReservationResponse reservation = circuitBreakers.call(
                    "product-service", () -> productClient.reserveStock(
                            request.productId(),
                            new StockReservationRequest(
                                    reservationId, request.quantity())));
            if (!isReservation(reservation, reservationId,
                    request.productId(), request.quantity(), "RESERVED")) {
                order.setStatus(OrderStatus.STOCK_RESERVATION_UNKNOWN);
                orderStateWriter.save(order);
                throw dependencyUnavailable("Product Service could not confirm stock",
                        order.getId(), null);
            }
        } catch (FeignException.Conflict ex) {
            order.setStatus(OrderStatus.STOCK_UNAVAILABLE);
            orderStateWriter.save(order);
            throw new OrderProcessingException(HttpStatus.CONFLICT,
                    "Insufficient stock or reservation conflict for product ID: "
                            + request.productId(), order.getId(), ex);
        } catch (FeignException.NotFound ex) {
            order.setStatus(OrderStatus.STOCK_UNAVAILABLE);
            orderStateWriter.save(order);
            throw new OrderProcessingException(HttpStatus.NOT_FOUND,
                    "Product no longer exists: " + request.productId(),
                    order.getId(), ex);
        } catch (FeignException ex) {
            order.setStatus(OrderStatus.STOCK_RESERVATION_UNKNOWN);
            orderStateWriter.save(order);
            throw dependencyUnavailable("Stock reservation outcome is unknown",
                    order.getId(), ex);
        } catch (CallNotPermittedException ex) {
            order.setStatus(OrderStatus.STOCK_RESERVATION_UNKNOWN);
            orderStateWriter.save(order);
            throw dependencyUnavailable("Product Service circuit breaker is open",
                    order.getId(), ex);
        }

        order.setStatus(OrderStatus.PAYMENT_PENDING);
        orderStateWriter.save(order);
        return processPayment(order, request.paymentMethod());
    }

    public Order reconcilePayment(Long orderId) {
        Order order = getOrderById(orderId);
        if (order.getStatus() != OrderStatus.PAYMENT_UNKNOWN) {
            return order;
        }

        List<PaymentResponse> payments;
        try {
            payments = circuitBreakers.call("payment-service",
                    () -> paymentClient.getPaymentsByOrderId(orderId));
        } catch (FeignException ex) {
            throw dependencyUnavailable("Payment Service", orderId, ex);
        } catch (CallNotPermittedException ex) {
            throw dependencyUnavailable("Payment Service circuit breaker is open",
                    orderId, ex);
        }
        if (payments.isEmpty()) {
            throw new OrderProcessingException(HttpStatus.SERVICE_UNAVAILABLE,
                    "No payment record is visible yet; the order remains "
                            + "PAYMENT_UNKNOWN and stock remains reserved",
                    orderId);
        }
        PaymentResponse payment = payments.get(payments.size() - 1);
        return applyPaymentResult(order, payment);
    }

    public Order retryStockReservation(Long orderId) {
        Order order = getOrderById(orderId);
        if (order.getStatus() != OrderStatus.STOCK_RESERVATION_PENDING
                && order.getStatus() != OrderStatus.STOCK_RESERVATION_UNKNOWN) {
            return order;
        }
        try {
            StockReservationResponse reservation = circuitBreakers.call(
                    "product-service", () -> productClient.reserveStock(
                            order.getProductId(), new StockReservationRequest(
                                    reservationId(orderId), order.getQuantity())));
            if (!isReservation(reservation, reservationId(orderId),
                    order.getProductId(), order.getQuantity(), "RESERVED")) {
                throw dependencyUnavailable(
                        "Product Service could not confirm stock",
                        orderId, null);
            }
        } catch (FeignException ex) {
            throw dependencyUnavailable("Stock reservation outcome is unknown",
                    orderId, ex);
        } catch (CallNotPermittedException ex) {
            throw dependencyUnavailable("Product Service circuit breaker is open",
                    orderId, ex);
        }
        order.setStatus(OrderStatus.PAYMENT_PENDING);
        orderStateWriter.save(order);
        return processPayment(order, order.getPaymentMethod());
    }

    public Order retryStockCompensation(Long orderId) {
        Order order = getOrderById(orderId);
        if (order.getStatus() != OrderStatus.COMPENSATION_PENDING) {
            return order;
        }
        releaseStock(order);
        order.setStatus(OrderStatus.PAYMENT_FAILED);
        return orderStateWriter.save(order);
    }

    // 1. Place a single order
    public Order placeOrder(Order order) {
        validateUserExists(order.getUserId());
        order.setUnitPrice(getCatalogPrice(order.getProductId(), null));
        prepareOrder(order);

        return orderStateWriter.save(order);
    }

    // 2. Place multiple orders
    public List<Order> placeOrders(List<Order> orders) {

        for (Order order : orders) {
            validateUserExists(order.getUserId());
            order.setUnitPrice(getCatalogPrice(order.getProductId(), null));
            prepareOrder(order);
        }

        return orderStateWriter.saveAll(orders);
    }

    // 3. Get all orders
    public List<Order> getAllOrders() {

        return orderRepository.findAll();
    }

    // 4. Get order by ID
    public Order getOrderById(Long id) {

        return orderRepository.findById(id)
                .orElseThrow(() -> new OrderNotFoundException(id));
    }

    // 5. Get orders by user ID
    public List<Order> getOrdersByUserId(Long userId) {

        return orderRepository.findByUserId(userId);
    }

    // 6. Get orders by product ID
    public List<Order> getOrdersByProductId(Long productId) {

        return orderRepository.findByProductId(productId);
    }

    // 7. Get orders by status
    public List<Order> getOrdersByStatus(OrderStatus status) {

        return orderRepository.findByStatus(status);
    }

    // 8. Update order status
    @Transactional
    public Order updateOrderStatus(Long id, OrderStatus newStatus) {

        Order order = getOrderById(id);

        OrderStatus currentStatus = order.getStatus();

        // Reject missing status
        if (newStatus == null) {
            throw new InvalidOrderStatusException(
                    "Order status is required");
        }

        // Allow repeated requests for the same status
        if (currentStatus == newStatus) {
            return order;
        }

        if (order.getPaymentMethod() != null
                && !isValidCheckoutStatusTransition(currentStatus, newStatus)) {
            throw new InvalidOrderStatusException(
                    "Checkout status is managed by payment and inventory processing");
        }

        // Validate status transition
        if (!isValidStatusTransition(currentStatus, newStatus)) {

            throw new InvalidOrderStatusException(
                    "Cannot change order status from "
                    + currentStatus + " to " + newStatus);
        }

        order.setStatus(newStatus);

        return orderStateWriter.save(order);
    }

    // 9. Cancel an order
    @Transactional
    public Order cancelOrder(Long id) {
        Order order = getOrderById(id);
        if (order.getPaymentMethod() != null
                && order.getStatus() != OrderStatus.STOCK_UNAVAILABLE
                && order.getStatus() != OrderStatus.PAYMENT_FAILED) {
            throw new InvalidOrderStatusException(
                    "Checkout orders cannot be cancelled until payment and "
                            + "inventory outcomes are definitive");
        }
        return updateOrderStatus(id, OrderStatus.CANCELLED);
    }

    // Prepare order before saving
    private void prepareOrder(Order order) {

        // Always generate a new order ID
        order.setId(null);

        // Calculate total amount
        BigDecimal totalAmount = order.getUnitPrice()
                .multiply(BigDecimal.valueOf(order.getQuantity()));

        order.setTotalAmount(totalAmount);

        // Set initial order status
        order.setStatus(OrderStatus.PENDING);

        // Set order creation date
        order.setOrderDate(LocalDateTime.now());
    }

    private void validateUserExists(Long userId) {
        try {
            var user = circuitBreakers.call("user-service",
                    () -> userClient.getUserById(userId));
            if (user == null || !userId.equals(user.id())) {
                throw new OrderProcessingException(HttpStatus.BAD_GATEWAY,
                        "User Service returned an invalid user response", null);
            }
        } catch (FeignException.NotFound ex) {
            throw new OrderProcessingException(HttpStatus.NOT_FOUND,
                    "User not found with ID: " + userId, null, ex);
        } catch (FeignException ex) {
            if (ex.status() == HttpStatus.NOT_FOUND.value()) {
                throw new OrderProcessingException(HttpStatus.NOT_FOUND,
                        "User not found with ID: " + userId, null, ex);
            }
            throw dependencyUnavailable("User Service", null, ex);
        } catch (CallNotPermittedException ex) {
            throw dependencyUnavailable(
                    "User Service circuit breaker is open", null, ex);
        }
    }

    private BigDecimal getCatalogPrice(Long productId, Long orderId) {
        ProductResponse product;
        try {
            product = circuitBreakers.call("product-service",
                    () -> productClient.getProductById(productId));
        } catch (FeignException.NotFound ex) {
            throw new OrderProcessingException(HttpStatus.NOT_FOUND,
                    "Product not found with ID: " + productId, orderId, ex);
        } catch (FeignException ex) {
            if (ex.status() == HttpStatus.NOT_FOUND.value()) {
                throw new OrderProcessingException(HttpStatus.NOT_FOUND,
                        "Product not found with ID: " + productId, orderId, ex);
            }
            throw dependencyUnavailable("Product Service", orderId, ex);
        } catch (CallNotPermittedException ex) {
            throw dependencyUnavailable(
                    "Product Service circuit breaker is open", orderId, ex);
        }
        if (product == null || product.price() == null
                || product.price().signum() <= 0) {
            throw new OrderProcessingException(HttpStatus.BAD_GATEWAY,
                    "Product Service returned an invalid price", orderId);
        }
        return product.price();
    }

    private Order processPayment(Order order, String paymentMethod) {
        PaymentResponse payment;
        try {
            payment = circuitBreakers.call("payment-service",
                    () -> paymentClient.processPayment(new PaymentRequest(
                            order.getId(), order.getTotalAmount(), paymentMethod)));
        } catch (FeignException.Conflict ex) {
            try {
                List<PaymentResponse> knownPayments =
                        circuitBreakers.call("payment-service",
                                () -> paymentClient.getPaymentsByOrderId(order.getId()));
                if (!knownPayments.isEmpty()) {
                    return applyPaymentResult(order,
                            knownPayments.get(knownPayments.size() - 1));
                }
            } catch (FeignException | CallNotPermittedException lookupFailure) {
                ex.addSuppressed(lookupFailure);
            }
            order.setStatus(OrderStatus.PAYMENT_UNKNOWN);
            orderStateWriter.save(order);
            throw dependencyUnavailable("Payment outcome is unknown",
                    order.getId(), ex);
        } catch (FeignException ex) {
            if (ex.status() >= 400 && ex.status() < 500) {
                order.setStatus(OrderStatus.COMPENSATION_PENDING);
                orderStateWriter.save(order);
                releaseStock(order);
                order.setStatus(OrderStatus.PAYMENT_FAILED);
                return orderStateWriter.save(order);
            }
            order.setStatus(OrderStatus.PAYMENT_UNKNOWN);
            orderStateWriter.save(order);
            throw dependencyUnavailable("Payment outcome is unknown",
                    order.getId(), ex);
        } catch (CallNotPermittedException ex) {
            order.setStatus(OrderStatus.PAYMENT_UNKNOWN);
            orderStateWriter.save(order);
            throw dependencyUnavailable("Payment Service circuit breaker is open",
                    order.getId(), ex);
        }
        return applyPaymentResult(order, payment);
    }

    private Order applyPaymentResult(Order order, PaymentResponse payment) {
        if (payment == null || payment.status() == null) {
            order.setStatus(OrderStatus.PAYMENT_UNKNOWN);
            orderStateWriter.save(order);
            throw dependencyUnavailable(
                    "Payment Service returned no definitive payment status",
                    order.getId(), null);
        }
        if (!order.getId().equals(payment.orderId())
                || payment.amount() == null
                || payment.amount().compareTo(order.getTotalAmount()) != 0
                || !order.getPaymentMethod().equals(payment.paymentMethod())) {
            order.setStatus(OrderStatus.PAYMENT_UNKNOWN);
            orderStateWriter.save(order);
            throw new OrderProcessingException(HttpStatus.BAD_GATEWAY,
                    "Payment Service response does not match the order; "
                            + "payment outcome requires reconciliation",
                    order.getId());
        }
        if ("SUCCESS".equals(payment.status())) {
            order.setStatus(OrderStatus.CONFIRMED);
            return orderStateWriter.save(order);
        }
        if ("FAILED".equals(payment.status())) {
            order.setStatus(OrderStatus.COMPENSATION_PENDING);
            orderStateWriter.save(order);
            releaseStock(order);
            order.setStatus(OrderStatus.PAYMENT_FAILED);
            return orderStateWriter.save(order);
        }
        order.setStatus(OrderStatus.PAYMENT_UNKNOWN);
        orderStateWriter.save(order);
        throw dependencyUnavailable("Payment is not in a final state",
                order.getId(), null);
    }

    private void releaseStock(Order order) {
        try {
            StockReservationResponse released = circuitBreakers.call(
                    "product-service",
                    () -> productClient.releaseStock(reservationId(order.getId())));
            if (!isReservation(released, reservationId(order.getId()),
                    order.getProductId(), order.getQuantity(), "RELEASED")) {
                order.setStatus(OrderStatus.COMPENSATION_PENDING);
                orderStateWriter.save(order);
                throw dependencyUnavailable(
                        "Product Service could not confirm stock release",
                        order.getId(), null);
            }

        } catch (FeignException ex) {
            order.setStatus(OrderStatus.COMPENSATION_PENDING);
            orderStateWriter.save(order);
            throw dependencyUnavailable(
                    "Payment failed but stock release is pending",
                    order.getId(), ex);
        } catch (CallNotPermittedException ex) {
            order.setStatus(OrderStatus.COMPENSATION_PENDING);
            orderStateWriter.save(order);
            throw dependencyUnavailable(
                    "Product Service circuit breaker is open; stock release is pending",
                    order.getId(), ex);
        }
    }

    private String reservationId(Long orderId) {
        return "order-" + orderId;
    }

    private boolean isReservation(StockReservationResponse reservation,
                                  String reservationId,
                                  Long productId,
                                  int quantity,
                                  String status) {
        return reservation != null
                && reservationId.equals(reservation.reservationId())
                && productId.equals(reservation.productId())
                && quantity == reservation.quantity()
                && status.equals(reservation.status());
    }

    private void validatePaymentMethod(String method) {
        try {
            if (!java.util.Set.of("UPI", "DEBIT_CARD", "CREDIT_CARD",
                    "NET_BANKING").contains(method)) {
                throw new IllegalArgumentException("Invalid payment method");
            }
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new InvalidOrderStatusException("Invalid payment method");
        }
    }

    private OrderProcessingException dependencyUnavailable(
            String dependency, Long orderId, Throwable cause) {
        return new OrderProcessingException(HttpStatus.SERVICE_UNAVAILABLE,
                dependency + " is unavailable or its result could not be confirmed"
                        + (orderId == null ? "" : "; order ID: " + orderId),
                orderId, cause);
    }

    // Validate allowed order status transitions
    private boolean isValidStatusTransition(
            OrderStatus currentStatus,
            OrderStatus newStatus) {

        return switch (currentStatus) {

            case PENDING ->
                    newStatus == OrderStatus.CONFIRMED
                    || newStatus == OrderStatus.PAYMENT_FAILED
                    || newStatus == OrderStatus.CANCELLED;

            case STOCK_UNAVAILABLE -> newStatus == OrderStatus.CANCELLED;
            case STOCK_RESERVATION_PENDING, STOCK_RESERVATION_UNKNOWN,
                    PAYMENT_PENDING, PAYMENT_UNKNOWN, COMPENSATION_PENDING -> false;
            case CONFIRMED ->
                    newStatus == OrderStatus.SHIPPED
                    || newStatus == OrderStatus.CANCELLED;

            case PAYMENT_FAILED ->
                    newStatus == OrderStatus.PENDING
                    || newStatus == OrderStatus.CANCELLED;

            case SHIPPED ->
                    newStatus == OrderStatus.DELIVERED;

            case DELIVERED, CANCELLED -> false;
        };
    }

    private boolean isValidCheckoutStatusTransition(
            OrderStatus currentStatus, OrderStatus newStatus) {
        return (currentStatus == OrderStatus.CONFIRMED
                    && newStatus == OrderStatus.SHIPPED)
                || (currentStatus == OrderStatus.SHIPPED
                    && newStatus == OrderStatus.DELIVERED)
                || ((currentStatus == OrderStatus.STOCK_UNAVAILABLE
                        || currentStatus == OrderStatus.PAYMENT_FAILED)
                    && newStatus == OrderStatus.CANCELLED);
    }
}
