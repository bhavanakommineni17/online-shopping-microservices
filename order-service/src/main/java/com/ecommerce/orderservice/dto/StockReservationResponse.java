package com.ecommerce.orderservice.dto;

public record StockReservationResponse(
        String reservationId,
        Long productId,
        int quantity,
        String status) {
}
