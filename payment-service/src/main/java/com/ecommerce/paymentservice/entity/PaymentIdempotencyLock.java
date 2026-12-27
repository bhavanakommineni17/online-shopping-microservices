package com.ecommerce.paymentservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "payment_idempotency_locks")
public class PaymentIdempotencyLock {

    @Id
    @Column(name = "order_id", nullable = false, updatable = false)
    private Long orderId;

    protected PaymentIdempotencyLock() {
    }

    public PaymentIdempotencyLock(Long orderId) {
        this.orderId = orderId;
    }
}
