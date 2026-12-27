
package com.ecommerce.paymentservice.service;

import com.ecommerce.paymentservice.entity.Payment;
import com.ecommerce.paymentservice.entity.PaymentStatus;
import com.ecommerce.paymentservice.entity.PaymentMethod;
import com.ecommerce.paymentservice.exception.PaymentNotFoundException;
import com.ecommerce.paymentservice.exception.DuplicatePaymentException;
import com.ecommerce.paymentservice.repository.PaymentRepository;
import com.ecommerce.paymentservice.repository.PaymentIdempotencyLockRepository;
import com.ecommerce.paymentservice.messaging.PaymentEventPublisher;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentIdempotencyLockRepository idempotencyLockRepository;
    private final PaymentEventPublisher paymentEventPublisher;

    // Constructor injection
    public PaymentService(PaymentRepository paymentRepository,
                          PaymentIdempotencyLockRepository idempotencyLockRepository,
                          PaymentEventPublisher paymentEventPublisher) {
        this.paymentRepository = paymentRepository;
        this.idempotencyLockRepository = idempotencyLockRepository;
        this.paymentEventPublisher = paymentEventPublisher;
    }

    // 1. Process a single payment
    @Transactional
    public Payment processPayment(Payment request) {
        return processIdempotently(request);
    }

    // 2. Process multiple payments
    @Transactional
    public List<Payment> processPayments(List<Payment> requests) {

        Set<Long> orderIds = new HashSet<>();
        for (Payment request : requests) {

            // Prevent repeated order IDs within the same batch
            if (!orderIds.add(request.getOrderId())) {

                throw new DuplicatePaymentException(
                        request.getOrderId());
            }

        }

        orderIds.stream().sorted().forEach(this::lockOrder);
        List<Payment> payments = new ArrayList<>();
        for (Payment request : requests) {
            payments.add(processIdempotently(request));
        }
        return payments;
    }

    // 3. Get all payments
    public List<Payment> getAllPayments() {

        return paymentRepository.findAll();
    }

    // 4. Get payment by ID
    public Payment getPaymentById(Long id) {

        return paymentRepository.findById(id)
                .orElseThrow(() ->
                        new PaymentNotFoundException(id));
    }

    // 5. Get payments by order ID
    public List<Payment> getPaymentsByOrderId(Long orderId) {

        return paymentRepository.findByOrderId(orderId);
    }

    // 6. Get payments by status
    public List<Payment> getPaymentsByStatus(
            PaymentStatus status) {

        return paymentRepository.findByStatus(status);
    }

    // 7. Get payments by payment method
    public List<Payment> getPaymentsByMethod(
            PaymentMethod paymentMethod) {

        return paymentRepository.findByPaymentMethod(
                paymentMethod);
    }

    // 8. Get payment by transaction ID
    public Payment getPaymentByTransactionId(
            String transactionId) {

        return paymentRepository
                .findByTransactionId(transactionId)
                .orElseThrow(() ->
                        new PaymentNotFoundException(
                                "Payment not found with transaction ID: "
                                + transactionId));
    }

    private Payment processIdempotently(Payment request) {
        lockOrder(request.getOrderId());
        Payment existing = paymentRepository
                .findFirstByOrderIdAndStatusOrderByIdDesc(
                        request.getOrderId(), PaymentStatus.SUCCESS)
                .or(() -> paymentRepository.findFirstByOrderIdOrderByIdDesc(
                        request.getOrderId()))
                .orElse(null);
        if (existing != null) {
            if (existing.getAmount().compareTo(request.getAmount()) == 0
                    && existing.getPaymentMethod() == request.getPaymentMethod()) {
                return existing;
            }
            throw new DuplicatePaymentException(request.getOrderId());
        }
        Payment payment = paymentRepository.saveAndFlush(preparePayment(request));
        paymentEventPublisher.enqueue(payment);
        return payment;
    }

    private void lockOrder(Long orderId) {
        idempotencyLockRepository.insertIfMissing(orderId);
        idempotencyLockRepository.findByOrderIdForUpdate(orderId)
                .orElseThrow(() -> new IllegalStateException(
                        "Could not acquire payment idempotency lock for order "
                                + orderId));
    }

    // Prepare a new payment
    private Payment preparePayment(Payment request) {

        Payment payment = new Payment(
                request.getOrderId(),
                request.getAmount(),
                request.getPaymentMethod());

        payment.setStatus(
                simulatePayment(request.getAmount()));

        return payment;
    }

    // Simulate payment processing
    private PaymentStatus simulatePayment(BigDecimal amount) {

        BigDecimal maximumAmount =
                new BigDecimal("200000.00");

        if (amount.compareTo(maximumAmount) > 0) {

            return PaymentStatus.FAILED;
        }

        return PaymentStatus.SUCCESS;
    }
}
