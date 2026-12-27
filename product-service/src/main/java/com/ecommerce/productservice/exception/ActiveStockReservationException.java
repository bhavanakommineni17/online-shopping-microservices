package com.ecommerce.productservice.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class ActiveStockReservationException extends RuntimeException {

    public ActiveStockReservationException(Long productId) {
        super("Product cannot be deleted while stock is reserved: " + productId);
    }
}
