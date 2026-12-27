package com.ecommerce.orderservice.messaging;

import com.ecommerce.orderservice.entity.Order;
import com.ecommerce.orderservice.repository.OrderRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderStateWriter {

    private final OrderRepository orderRepository;
    private final EventOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public OrderStateWriter(OrderRepository orderRepository,
                            EventOutboxRepository outboxRepository,
                            ObjectMapper objectMapper) {
        this.orderRepository = orderRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Order save(Order order) {
        Order saved = orderRepository.saveAndFlush(order);
        enqueueStatus(saved);
        return saved;
    }

    @Transactional
    public Order saveAndFlush(Order order) {
        return save(order);
    }

    @Transactional
    public List<Order> saveAll(List<Order> orders) {
        List<Order> saved = new ArrayList<>();
        for (Order order : orders) {
            saved.add(save(order));
        }
        return saved;
    }

    private void enqueueStatus(Order order) {
        String eventId = UUID.randomUUID().toString();
        OrderStatusEvent event = new OrderStatusEvent(eventId, order.getId(),
                order.getStatus().name(), Instant.now());
        try {
            outboxRepository.save(new OutboxEvent(eventId, "order.status",
                    objectMapper.writeValueAsString(event)));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Could not serialize order status event", ex);
        }
    }
}
