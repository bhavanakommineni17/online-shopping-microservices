package com.ecommerce.paymentservice.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OrderStatusEventListener {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(OrderStatusEventListener.class);
    private final ProcessedEventRepository processedEvents;

    public OrderStatusEventListener(ProcessedEventRepository processedEvents) {
        this.processedEvents = processedEvents;
    }

    @RabbitListener(queues = RabbitEventConfiguration.QUEUE)
    @Transactional
    public void handle(OrderStatusEvent event) {
        processedEvents.insertIfMissing(event.eventId());
        ProcessedEvent inboxEvent = processedEvents
                .findByEventIdForUpdate(event.eventId())
                .orElseThrow(() -> new IllegalStateException(
                        "Could not persist incoming order event "
                                + event.eventId()));
        if (inboxEvent.isProcessed()) {
            return;
        }
        inboxEvent.markProcessed();
        LOGGER.info("Recorded order status event {} for order {}: {}",
                event.eventId(), event.orderId(), event.status());
    }
}
