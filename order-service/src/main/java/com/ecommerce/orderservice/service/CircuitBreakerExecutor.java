package com.ecommerce.orderservice.service;

import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.time.Duration;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

@Component
public class CircuitBreakerExecutor {

    private final CircuitBreakerRegistry registry;

    public CircuitBreakerExecutor() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .ignoreException(error -> error instanceof FeignException feign
                        && feign.status() >= 400 && feign.status() < 500)
                .build();
        this.registry = CircuitBreakerRegistry.of(config);
    }

    public <T> T call(String serviceName, Supplier<T> operation) {
        CircuitBreaker breaker = registry.circuitBreaker(serviceName);
        try {
            return breaker.executeSupplier(operation);
        } catch (CallNotPermittedException ex) {
            throw ex;
        }
    }
}
