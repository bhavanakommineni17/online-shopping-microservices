package com.ecommerce.productservice.dto;

import com.ecommerce.productservice.entity.ReservationStatus;

public record StockReservationResponse(
        String reservationId,
        Long productId,
        int quantity,
        ReservationStatus status) {
}
