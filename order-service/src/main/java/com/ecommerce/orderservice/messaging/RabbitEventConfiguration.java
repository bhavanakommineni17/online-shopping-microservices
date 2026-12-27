package com.ecommerce.orderservice.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;

@Configuration
public class RabbitEventConfiguration {

    public static final String EXCHANGE = "ecommerce.events";
    public static final String QUEUE = "order.payment-status";

    @Bean
    Jackson2JsonMessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    TopicExchange ecommerceEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    Queue orderPaymentStatusQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    Binding orderPaymentStatusBinding(Queue orderPaymentStatusQueue,
                                      TopicExchange ecommerceEventsExchange) {
        return BindingBuilder.bind(orderPaymentStatusQueue)
                .to(ecommerceEventsExchange).with("payment.status");
    }
}
