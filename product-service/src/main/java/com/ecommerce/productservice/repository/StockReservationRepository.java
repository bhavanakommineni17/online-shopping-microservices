package com.ecommerce.productservice.repository;

import com.ecommerce.productservice.entity.StockReservation;
import com.ecommerce.productservice.entity.ReservationStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockReservationRepository extends JpaRepository<StockReservation, String> {

    long countByProductIdAndStatus(Long productId, ReservationStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select reservation from StockReservation reservation where reservation.reservationId = :id")
    Optional<StockReservation> findByIdForUpdate(@Param("id") String id);
}
