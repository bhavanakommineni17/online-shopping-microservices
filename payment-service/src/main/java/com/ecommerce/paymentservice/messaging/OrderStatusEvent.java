package com.ecommerce.paymentservice.messaging;

import java.time.Instant;

public record OrderStatusEvent(
        String eventId,
        Long orderId,
        String status,
        Instant occurredAt) {
}
