package com.ecommerce.productservice.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(Long productId, int requestedQuantity) {
        super("Insufficient stock for product ID " + productId
                + "; requested quantity: " + requestedQuantity);
    }
}
