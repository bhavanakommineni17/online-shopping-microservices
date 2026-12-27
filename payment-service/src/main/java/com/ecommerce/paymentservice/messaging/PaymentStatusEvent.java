package com.ecommerce.paymentservice.messaging;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentStatusEvent(
        String eventId,
        Long paymentId,
        Long orderId,
        BigDecimal amount,
        String paymentMethod,
        String status,
        String transactionId,
        Instant occurredAt) {
}
