package com.ecommerce.productservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record StockReservationRequest(
        @NotBlank @Size(max = 80) String reservationId,
        @Positive int quantity) {
}
