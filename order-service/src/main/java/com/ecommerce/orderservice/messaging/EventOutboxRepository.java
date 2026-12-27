package com.ecommerce.orderservice.messaging;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventOutboxRepository extends JpaRepository<OutboxEvent, String> {

    List<OutboxEvent> findTop20ByPublishedAtIsNullOrderByCreatedAtAsc();
}
