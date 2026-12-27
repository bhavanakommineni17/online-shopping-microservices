
package com.ecommerce.paymentservice.controller;

import com.ecommerce.paymentservice.entity.Payment;
import com.ecommerce.paymentservice.entity.PaymentStatus;
import com.ecommerce.paymentservice.entity.PaymentMethod;
import com.ecommerce.paymentservice.service.PaymentService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    // Constructor injection
    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // 1. Process a single payment
    @PostMapping
    public ResponseEntity<Payment> processPayment(
            @Valid @RequestBody Payment payment) {

        return new ResponseEntity<>(
                paymentService.processPayment(payment),
                HttpStatus.CREATED);
    }

    // 2. Process multiple payments
    @PostMapping("/bulk")
    public ResponseEntity<List<Payment>> processPayments(
            @RequestBody @NotEmpty
            List<@NotNull @Valid Payment> payments) {

        return new ResponseEntity<>(
                paymentService.processPayments(payments),
                HttpStatus.CREATED);
    }

    // 3. Get all payments
    @GetMapping
    public ResponseEntity<List<Payment>> getAllPayments() {

        return ResponseEntity.ok(
                paymentService.getAllPayments());
    }

    // 4. Get payment by ID
    @GetMapping("/{id}")
    public ResponseEntity<Payment> getPaymentById(
            @PathVariable @Positive Long id) {

        return ResponseEntity.ok(
                paymentService.getPaymentById(id));
    }

    // 5. Get payments by order ID
    @GetMapping("/order/{orderId}")
    public ResponseEntity<List<Payment>> getPaymentsByOrderId(
            @PathVariable @Positive Long orderId) {

        return ResponseEntity.ok(
                paymentService.getPaymentsByOrderId(orderId));
    }

    // 6. Get payments by status
    @GetMapping("/status/{status}")
    public ResponseEntity<List<Payment>> getPaymentsByStatus(
            @PathVariable PaymentStatus status) {

        return ResponseEntity.ok(
                paymentService.getPaymentsByStatus(status));
    }

    // 7. Get payments by payment method
    @GetMapping("/method/{paymentMethod}")
    public ResponseEntity<List<Payment>> getPaymentsByMethod(
            @PathVariable PaymentMethod paymentMethod) {

        return ResponseEntity.ok(
                paymentService.getPaymentsByMethod(
                        paymentMethod));
    }

    // 8. Get payment by transaction ID
    @GetMapping("/transaction/{transactionId}")
    public ResponseEntity<Payment> getPaymentByTransactionId(
            @PathVariable String transactionId) {

        return ResponseEntity.ok(
                paymentService.getPaymentByTransactionId(
                        transactionId));
    }
}
