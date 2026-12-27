package com.ecommerce.orderservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OrderRequest(

        @NotNull(message = "User ID is required")
        @Positive(message = "User ID must be positive")
        Long userId,

        @NotNull(message = "Product ID is required")
        @Positive(message = "Product ID must be positive")
        Long productId,

        @Positive(message = "Quantity must be greater than zero")
        int quantity,

        @NotBlank(message = "Payment method is required")
        @Pattern(
            regexp = "UPI|DEBIT_CARD|CREDIT_CARD|NET_BANKING",
            message = "Invalid payment method"
        )
        String paymentMethod

) {
}