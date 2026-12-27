package com.ecommerce.orderservice.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ecommerce.orderservice.client.PaymentClient;
import com.ecommerce.orderservice.client.ProductClient;
import com.ecommerce.orderservice.client.UserClient;
import com.ecommerce.orderservice.dto.OrderRequest;
import com.ecommerce.orderservice.dto.PaymentRequest;
import com.ecommerce.orderservice.dto.PaymentResponse;
import com.ecommerce.orderservice.dto.ProductResponse;
import com.ecommerce.orderservice.dto.StockReservationResponse;
import com.ecommerce.orderservice.dto.UserResponse;
import com.ecommerce.orderservice.entity.Order;
import com.ecommerce.orderservice.entity.OrderStatus;
import com.ecommerce.orderservice.exception.OrderProcessingException;
import com.ecommerce.orderservice.messaging.OrderStateWriter;
import com.ecommerce.orderservice.repository.OrderRepository;
import feign.FeignException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderServiceCheckoutTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private UserClient userClient;
    @Mock
    private ProductClient productClient;
    @Mock
    private PaymentClient paymentClient;
    @Mock
    private OrderStateWriter orderStateWriter;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, userClient,
                productClient, paymentClient, new CircuitBreakerExecutor(),
                orderStateWriter);
    }

    private void useValidReferences() {
        when(userClient.getUserById(3L))
                .thenReturn(new UserResponse(3L, "Test", "test@example.com",
                        "000", "Test Address"));
        when(productClient.getProductById(7L))
                .thenReturn(new ProductResponse(7L, "Test item", "",
                        new BigDecimal("19.99"), 4));
        doAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(42L);
            return order;
        }).when(orderStateWriter).saveAndFlush(any(Order.class));
        when(orderStateWriter.save(any(Order.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void checkoutUsesCatalogPriceAndConfirmsSuccessfulPayment() {
        useValidReferences();
        when(productClient.reserveStock(any(), any()))
                .thenReturn(new StockReservationResponse(
                        "order-42", 7L, 2, "RESERVED"));
        when(paymentClient.processPayment(any()))
                .thenReturn(new PaymentResponse(1L, 42L,
                        new BigDecimal("39.98"), "UPI", "SUCCESS",
                        "txn-1", LocalDateTime.now()));

        Order result = orderService.placeCheckoutOrder(
                new OrderRequest(3L, 7L, 2, "UPI"));

        assertEquals(new BigDecimal("19.99"), result.getUnitPrice());
        assertEquals(new BigDecimal("39.98"), result.getTotalAmount());
        assertEquals(OrderStatus.CONFIRMED, result.getStatus());
        ArgumentCaptor<PaymentRequest> paymentCaptor =
                ArgumentCaptor.forClass(PaymentRequest.class);
        verify(paymentClient).processPayment(paymentCaptor.capture());
        assertEquals(new BigDecimal("39.98"),
                paymentCaptor.getValue().amount());
    }

    @Test
    void ambiguousPaymentKeepsReservationAndMarksOrderUnknown() {
        useValidReferences();
        when(productClient.reserveStock(any(), any()))
                .thenReturn(new StockReservationResponse(
                        "order-42", 7L, 2, "RESERVED"));
        when(paymentClient.processPayment(any()))
                .thenThrow(org.mockito.Mockito.mock(
                        FeignException.ServiceUnavailable.class));

        OrderProcessingException exception = assertThrows(
                OrderProcessingException.class,
                () -> orderService.placeCheckoutOrder(
                        new OrderRequest(3L, 7L, 2, "UPI")));

        assertEquals(42L, exception.getOrderId());
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderStateWriter, org.mockito.Mockito.atLeastOnce())
                .save(orderCaptor.capture());
        assertEquals(OrderStatus.PAYMENT_UNKNOWN,
                orderCaptor.getAllValues().get(
                        orderCaptor.getAllValues().size() - 1).getStatus());
        verify(productClient, never()).releaseStock("order-42");
    }

    @Test
    void unavailableStockReservationDoesNotCallPayment() {
        useValidReferences();
        when(productClient.reserveStock(any(), any()))
                .thenThrow(org.mockito.Mockito.mock(FeignException.Conflict.class));

        OrderProcessingException exception = assertThrows(
                OrderProcessingException.class,
                () -> orderService.placeCheckoutOrder(
                        new OrderRequest(3L, 7L, 2, "UPI")));

        assertEquals(409, exception.getStatus().value());
        verify(paymentClient, never()).processPayment(any());
        verify(productClient, never()).releaseStock("order-42");
    }

    @Test
    void paymentFailureReleasesTheReservation() {
        useValidReferences();
        when(productClient.reserveStock(any(), any()))
                .thenReturn(new StockReservationResponse(
                        "order-42", 7L, 2, "RESERVED"));
        when(paymentClient.processPayment(any()))
                .thenReturn(new PaymentResponse(1L, 42L,
                        new BigDecimal("39.98"), "UPI", "FAILED",
                        "txn-failed", LocalDateTime.now()));
        when(productClient.releaseStock("order-42"))
                .thenReturn(new StockReservationResponse(
                        "order-42", 7L, 2, "RELEASED"));

        Order result = orderService.placeCheckoutOrder(
                new OrderRequest(3L, 7L, 2, "UPI"));

        assertEquals(OrderStatus.PAYMENT_FAILED, result.getStatus());
        verify(productClient).releaseStock("order-42");
    }

    @Test
    void unknownUserIsRejectedBeforeProductLookupOrOrderCreation() {
        when(userClient.getUserById(3L))
                .thenThrow(org.mockito.Mockito.mock(FeignException.NotFound.class));

        OrderProcessingException exception = assertThrows(
                OrderProcessingException.class,
                () -> orderService.placeCheckoutOrder(
                        new OrderRequest(3L, 7L, 1, "UPI")));

        assertEquals(404, exception.getStatus().value());
        verify(productClient, never()).getProductById(7L);
        verify(orderStateWriter, never()).saveAndFlush(any(Order.class));
    }

    @Test
    void unknownProductIsRejectedBeforeOrderCreation() {
        when(userClient.getUserById(3L))
                .thenReturn(new UserResponse(3L, "Test", "test@example.com",
                        "000", "Test Address"));
        when(productClient.getProductById(7L))
                .thenThrow(org.mockito.Mockito.mock(FeignException.NotFound.class));

        OrderProcessingException exception = assertThrows(
                OrderProcessingException.class,
                () -> orderService.placeCheckoutOrder(
                        new OrderRequest(3L, 7L, 1, "UPI")));

        assertEquals(404, exception.getStatus().value());
        verify(orderStateWriter, never()).saveAndFlush(any(Order.class));
    }
}
