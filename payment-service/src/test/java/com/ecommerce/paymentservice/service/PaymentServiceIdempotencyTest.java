package com.ecommerce.paymentservice.service;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ecommerce.paymentservice.entity.Payment;
import com.ecommerce.paymentservice.entity.PaymentIdempotencyLock;
import com.ecommerce.paymentservice.entity.PaymentStatus;
import com.ecommerce.paymentservice.repository.PaymentIdempotencyLockRepository;
import com.ecommerce.paymentservice.repository.PaymentRepository;
import com.ecommerce.paymentservice.messaging.PaymentEventPublisher;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PaymentServiceIdempotencyTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private PaymentIdempotencyLockRepository lockRepository;
    @Mock
    private PaymentEventPublisher eventPublisher;

    @Test
    void sameOrderPaymentRequestReturnsExistingPayment() {
        PaymentService service = new PaymentService(paymentRepository,
                lockRepository, eventPublisher);
        Payment request = new Payment(12L, new BigDecimal("25.00"),
                com.ecommerce.paymentservice.entity.PaymentMethod.UPI);
        Payment persisted = new Payment(12L, new BigDecimal("25.00"),
                com.ecommerce.paymentservice.entity.PaymentMethod.UPI);
        persisted.setStatus(PaymentStatus.SUCCESS);
        AtomicBoolean persistedOnce = new AtomicBoolean(false);
        when(lockRepository.findByOrderIdForUpdate(12L))
                .thenReturn(Optional.of(new PaymentIdempotencyLock(12L)));
        when(paymentRepository.findFirstByOrderIdAndStatusOrderByIdDesc(
                12L, PaymentStatus.SUCCESS))
                .thenAnswer(invocation -> persistedOnce.get()
                        ? Optional.of(persisted) : Optional.empty());
        when(paymentRepository.findFirstByOrderIdOrderByIdDesc(12L))
                .thenReturn(Optional.empty());
        when(paymentRepository.saveAndFlush(any(Payment.class)))
                .thenAnswer(invocation -> {
                    persistedOnce.set(true);
                    return persisted;
                });

        Payment first = service.processPayment(request);
        Payment repeated = service.processPayment(request);

        assertSame(persisted, first);
        assertSame(first, repeated);
        verify(paymentRepository, times(1)).saveAndFlush(any(Payment.class));
    }
}
