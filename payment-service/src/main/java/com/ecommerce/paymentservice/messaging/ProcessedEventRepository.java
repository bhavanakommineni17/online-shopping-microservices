package com.ecommerce.paymentservice.messaging;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {

    @Modifying
    @Query(value = "INSERT IGNORE INTO payment_processed_events (event_id) "
            + "VALUES (:eventId)", nativeQuery = true)
    int insertIfMissing(@Param("eventId") String eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select event from ProcessedEvent event where event.eventId = :eventId")
    Optional<ProcessedEvent> findByEventIdForUpdate(
            @Param("eventId") String eventId);
}
