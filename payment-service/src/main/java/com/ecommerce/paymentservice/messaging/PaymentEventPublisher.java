package com.ecommerce.paymentservice.messaging;

import com.ecommerce.paymentservice.entity.Payment;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.nio.charset.StandardCharsets;

@Component
public class PaymentEventPublisher {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(PaymentEventPublisher.class);
    private final EventOutboxRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final RabbitTemplate rabbitTemplate;

    public PaymentEventPublisher(EventOutboxRepository outboxRepository,
                                 ObjectMapper objectMapper,
                                 RabbitTemplate rabbitTemplate) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Transactional
    public void enqueue(Payment payment) {
        String eventId = UUID.randomUUID().toString();
        PaymentStatusEvent event = new PaymentStatusEvent(eventId,
                payment.getId(), payment.getOrderId(), payment.getAmount(),
                payment.getPaymentMethod().name(), payment.getStatus().name(),
                payment.getTransactionId(),
                Instant.now());
        try {
            outboxRepository.save(new OutboxEvent(eventId, "payment.status",
                    objectMapper.writeValueAsString(event)));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException(
                    "Could not serialize payment status event", ex);
        }
    }

    @Scheduled(fixedDelayString = "${events.outbox.delay-ms:2000}")
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> pending =
                outboxRepository.findTop20ByPublishedAtIsNullOrderByCreatedAtAsc();
        for (OutboxEvent event : pending) {
            try {
                CorrelationData correlation = new CorrelationData(event.getEventId());
                MessageProperties properties = new MessageProperties();
                properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                rabbitTemplate.send(
                        RabbitEventConfiguration.EXCHANGE,
                        event.getRoutingKey(),
                        new Message(event.getPayload().getBytes(StandardCharsets.UTF_8),
                                properties),
                        correlation);
                var confirmation = correlation.getFuture().get(5, TimeUnit.SECONDS);
                if (!confirmation.isAck()) {
                    throw new AmqpException(
                            "Broker did not confirm event " + event.getEventId()
                                    + ": " + confirmation.getReason());
                }
                if (correlation.getReturned() != null) {
                    throw new AmqpException(
                            "Broker could not route event " + event.getEventId());
                }
                event.markPublished();
            } catch (AmqpException ex) {
                LOGGER.warn("Could not publish event {}; it remains in the outbox",
                        event.getEventId(), ex);
                return;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                LOGGER.warn("Interrupted while awaiting broker confirmation for event {}",
                        event.getEventId(), ex);
                return;
            } catch (ExecutionException | TimeoutException ex) {
                LOGGER.warn("Could not confirm event {}; it remains in the outbox",
                        event.getEventId(), ex);
                return;
            }
        }
    }
}
