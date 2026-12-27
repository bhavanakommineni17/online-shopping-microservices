package com.ecommerce.productservice.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ecommerce.productservice.entity.Product;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.ANY)
class ProductStockReservationTest {

    @Autowired
    private ProductRepository productRepository;
    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void conditionalReservationDoesNotAllowStockToBecomeNegative() {
        Product product = new Product("Limited stock", "", 4.50, 3);
        product = productRepository.saveAndFlush(product);

        assertEquals(1, productRepository.reserveStock(product.getId(), 2));
        assertEquals(0, productRepository.reserveStock(product.getId(), 2));
        productRepository.flush();
        entityManager.clear();
        assertEquals(1, productRepository.findById(product.getId())
                .orElseThrow().getQuantity());
    }
}
