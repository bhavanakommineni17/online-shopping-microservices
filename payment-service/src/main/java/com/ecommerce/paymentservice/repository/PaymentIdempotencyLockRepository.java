package com.ecommerce.paymentservice.repository;

import com.ecommerce.paymentservice.entity.PaymentIdempotencyLock;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentIdempotencyLockRepository
        extends JpaRepository<PaymentIdempotencyLock, Long> {

    @Modifying
    @Query(value = "INSERT IGNORE INTO payment_idempotency_locks (order_id) "
            + "VALUES (:orderId)", nativeQuery = true)
    int insertIfMissing(@Param("orderId") Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select paymentLock from PaymentIdempotencyLock paymentLock "
            + "where paymentLock.orderId = :orderId")
    Optional<PaymentIdempotencyLock> findByOrderIdForUpdate(
            @Param("orderId") Long orderId);
}
