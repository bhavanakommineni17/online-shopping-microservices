
package com.ecommerce.productservice.controller;

import com.ecommerce.productservice.entity.Product;
import com.ecommerce.productservice.service.ProductService;
import com.ecommerce.productservice.dto.StockReservationRequest;
import com.ecommerce.productservice.dto.StockReservationResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    // Create a single product
    @PostMapping
    public ResponseEntity<Product> addProduct(
            @Valid @RequestBody Product product) {
        return new ResponseEntity<>(
                productService.addProduct(product),
                HttpStatus.CREATED);
    }

    // Create multiple products (Bulk POST)
    @PostMapping("/bulk")
    public ResponseEntity<List<Product>> addProducts(
            @RequestBody @NotEmpty
            List<@NotNull @Valid Product> products) {
        return new ResponseEntity<>(
                productService.addProducts(products),
                HttpStatus.CREATED);
    }

    // Get all products
    @GetMapping
    public ResponseEntity<List<Product>> getAllProducts() {
        return ResponseEntity.ok(productService.getAllProducts());
    }

    // Get product by ID
    @GetMapping("/{id}")
    public ResponseEntity<Product> getProductById(
            @PathVariable Long id) {
        return ResponseEntity.ok(productService.getProductById(id));
    }

    @PostMapping("/{id}/reservations")
    public ResponseEntity<StockReservationResponse> reserveStock(
            @PathVariable Long id,
            @Valid @RequestBody StockReservationRequest request) {
        return ResponseEntity.ok(productService.reserveStock(id, request));
    }

    @PostMapping("/reservations/{reservationId}/release")
    public ResponseEntity<StockReservationResponse> releaseStock(
            @PathVariable String reservationId) {
        return ResponseEntity.ok(productService.releaseStock(reservationId));
    }

    // Update a product
    @PutMapping("/{id}")
    public ResponseEntity<Product> updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody Product product) {
        return ResponseEntity.ok(
                productService.updateProduct(id, product));
    }

    // Delete a product
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(
            @PathVariable Long id) {
        productService.deleteProduct(id);
        return ResponseEntity.noContent().build();
    }
}
