
package com.ecommerce.productservice.service;

import com.ecommerce.productservice.entity.Product;
import com.ecommerce.productservice.repository.ProductRepository;
import com.ecommerce.productservice.dto.StockReservationRequest;
import com.ecommerce.productservice.dto.StockReservationResponse;
import com.ecommerce.productservice.entity.StockReservation;
import com.ecommerce.productservice.entity.ReservationStatus;
import com.ecommerce.productservice.exception.ProductNotFoundException;
import com.ecommerce.productservice.exception.InsufficientStockException;
import com.ecommerce.productservice.exception.ReservationConflictException;
import com.ecommerce.productservice.exception.ReservationNotFoundException;
import com.ecommerce.productservice.exception.ActiveStockReservationException;
import com.ecommerce.productservice.repository.StockReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final StockReservationRepository reservationRepository;

    public ProductService(ProductRepository productRepository,
                          StockReservationRepository reservationRepository) {
        this.productRepository = productRepository;
        this.reservationRepository = reservationRepository;
    }

    // Create a single product
    public Product addProduct(Product product) {
        return productRepository.save(product);
    }

    // Create multiple products (Bulk POST)
    public List<Product> addProducts(List<Product> products) {
        return productRepository.saveAll(products);
    }

    // Get all products
    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    // Get product by ID
    public Product getProductById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Transactional
    public StockReservationResponse reserveStock(
            Long productId, StockReservationRequest request) {
        StockReservation existing = reservationRepository
                .findByIdForUpdate(request.reservationId())
                .orElse(null);
        if (existing != null) {
            validateReservation(existing, productId, request);
            return toResponse(existing);
        }

        productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));
        existing = reservationRepository.findByIdForUpdate(request.reservationId())
                .orElse(null);
        if (existing != null) {
            validateReservation(existing, productId, request);
            return toResponse(existing);
        }
        if (productRepository.reserveStock(productId, request.quantity()) == 0) {
            throw new InsufficientStockException(productId, request.quantity());
        }
        StockReservation reservation = reservationRepository.save(
                new StockReservation(request.reservationId(), productId,
                        request.quantity()));
        return toResponse(reservation);
    }

    @Transactional
    public StockReservationResponse releaseStock(String reservationId) {
        StockReservation reservation = reservationRepository
                .findByIdForUpdate(reservationId)
                .orElseThrow(() -> new ReservationNotFoundException(reservationId));
        if (reservation.getStatus() == ReservationStatus.RELEASED) {
            return toResponse(reservation);
        }

        productRepository.findByIdForUpdate(reservation.getProductId())
                .orElseThrow(() -> new ProductNotFoundException(
                        reservation.getProductId()));
        if (productRepository.releaseStock(reservation.getProductId(),
                reservation.getQuantity()) != 1) {
            throw new IllegalStateException(
                    "Could not restore reserved stock for product "
                            + reservation.getProductId());
        }
        reservation.release();
        return toResponse(reservation);
    }

    private StockReservationResponse toResponse(StockReservation reservation) {
        return new StockReservationResponse(reservation.getReservationId(),
                reservation.getProductId(), reservation.getQuantity(),
                reservation.getStatus());
    }

    private void validateReservation(StockReservation reservation,
                                     Long productId,
                                     StockReservationRequest request) {
        if (!reservation.getProductId().equals(productId)
                || reservation.getQuantity() != request.quantity()) {
            throw new ReservationConflictException(request.reservationId());
        }
    }

    // Update an existing product
    @Transactional
    public Product updateProduct(Long id, Product product) {
        Product existingProduct = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ProductNotFoundException(id));

        existingProduct.setName(product.getName());
        existingProduct.setDescription(product.getDescription());
        existingProduct.setPrice(product.getPrice());
        existingProduct.setQuantity(product.getQuantity());

        return productRepository.save(existingProduct);
    }

    // Delete a product
    @Transactional
    public void deleteProduct(Long id) {
        Product product = productRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        if (reservationRepository.countByProductIdAndStatus(
                id, ReservationStatus.RESERVED) > 0) {
            throw new ActiveStockReservationException(id);
        }
        productRepository.delete(product);
    }
}
