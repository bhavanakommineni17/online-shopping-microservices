package com.ecommerce.orderservice.exception;

import org.springframework.http.HttpStatus;

public class OrderProcessingException extends RuntimeException {

    private final HttpStatus status;
    private final Long orderId;

    public OrderProcessingException(HttpStatus status, String message, Long orderId) {
        super(message);
        this.status = status;
        this.orderId = orderId;
    }

    public OrderProcessingException(HttpStatus status, String message,
                                    Long orderId, Throwable cause) {
        super(message, cause);
        this.status = status;
        this.orderId = orderId;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public Long getOrderId() {
        return orderId;
    }
}
