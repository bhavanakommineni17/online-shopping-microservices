package com.ecommerce.orderservice.dto;

public record UserResponse(
        Long id,
        String name,
        String email,
        String phone,
        String address
) {
}