package com.ecommerce.productservice.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(HttpStatus.CONFLICT)
public class ReservationConflictException extends RuntimeException {

    public ReservationConflictException(String reservationId) {
        super("Reservation ID is already associated with different stock details: "
                + reservationId);
    }
}
