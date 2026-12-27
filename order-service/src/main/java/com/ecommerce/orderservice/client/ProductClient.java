package com.ecommerce.orderservice.client;

import com.ecommerce.orderservice.dto.ProductResponse;
import com.ecommerce.orderservice.dto.StockReservationRequest;
import com.ecommerce.orderservice.dto.StockReservationResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "PRODUCT-SERVICE")
public interface ProductClient {

    @GetMapping("/api/products/{id}")
    ProductResponse getProductById(@PathVariable("id") Long id);

    @org.springframework.web.bind.annotation.PostMapping(
            "/api/products/{id}/reservations")
    StockReservationResponse reserveStock(
            @PathVariable("id") Long id,
            @org.springframework.web.bind.annotation.RequestBody
            StockReservationRequest request);

    @org.springframework.web.bind.annotation.PostMapping(
            "/api/products/reservations/{reservationId}/release")
    StockReservationResponse releaseStock(
            @PathVariable("reservationId") String reservationId);
}