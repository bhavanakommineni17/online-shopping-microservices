package com.ecommerce.orderservice.messaging;

import com.ecommerce.orderservice.client.ProductClient;
import com.ecommerce.orderservice.entity.Order;
import com.ecommerce.orderservice.entity.OrderStatus;
import com.ecommerce.orderservice.repository.OrderRepository;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PaymentStatusEventListener {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(PaymentStatusEventListener.class);
    private final ProcessedEventRepository processedEvents;
    private final OrderRepository orderRepository;
    private final OrderStateWriter orderStateWriter;
    private final ProductClient productClient;

    public PaymentStatusEventListener(
            ProcessedEventRepository processedEvents,
            OrderRepository orderRepository,
            OrderStateWriter orderStateWriter,
            ProductClient productClient) {
        this.processedEvents = processedEvents;
        this.orderRepository = orderRepository;
        this.orderStateWriter = orderStateWriter;
        this.productClient = productClient;
    }

    @RabbitListener(queues = RabbitEventConfiguration.QUEUE)
    @Transactional
    public void handle(PaymentStatusEvent event) {
        processedEvents.insertIfMissing(event.eventId());
        ProcessedEvent inboxEvent = processedEvents
                .findByEventIdForUpdate(event.eventId())
                .orElseThrow(() -> new IllegalStateException(
                        "Could not persist incoming payment event "
                                + event.eventId()));
        if (inboxEvent.isProcessed()) {
            return;
        }

        Optional<Order> foundOrder = orderRepository.findById(event.orderId());
        if (foundOrder.isEmpty()) {
            LOGGER.error("Ignoring payment event {} for missing order {}",
                    event.eventId(), event.orderId());
            inboxEvent.markProcessed();
            return;
        }
        Order order = foundOrder.get();
        if (order.getPaymentMethod() == null
                || event.amount() == null
                || event.amount().compareTo(order.getTotalAmount()) != 0
                || !order.getPaymentMethod().equals(event.paymentMethod())) {
            LOGGER.error("Ignoring mismatched payment event {} for order {}",
                    event.eventId(), event.orderId());
            inboxEvent.markProcessed();
            return;
        }
        if (order.getStatus() == OrderStatus.PAYMENT_PENDING
                || order.getStatus() == OrderStatus.PAYMENT_UNKNOWN
                || (order.getStatus() == OrderStatus.COMPENSATION_PENDING
                    && "FAILED".equals(event.status()))) {
            if ("SUCCESS".equals(event.status())) {
                order.setStatus(OrderStatus.CONFIRMED);
                orderStateWriter.save(order);
            } else if ("FAILED".equals(event.status())) {
                order.setStatus(OrderStatus.COMPENSATION_PENDING);
                orderStateWriter.save(order);
                var released = productClient.releaseStock("order-" + order.getId());
                if (released == null
                        || !"RELEASED".equals(released.status())
                        || !("order-" + order.getId())
                                .equals(released.reservationId())
                        || !order.getProductId().equals(released.productId())
                        || order.getQuantity() != released.quantity()) {
                    throw new IllegalStateException(
                            "Product Service could not confirm stock release for order "
                                    + order.getId());
                }
                order.setStatus(OrderStatus.PAYMENT_FAILED);
                orderStateWriter.save(order);
            } else {
                LOGGER.error("Ignoring unsupported payment status {} in event {}",
                        event.status(), event.eventId());
            }
        }
        inboxEvent.markProcessed();
    }
}
