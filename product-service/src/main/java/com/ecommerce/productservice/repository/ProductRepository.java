
package com.ecommerce.productservice.repository;

import com.ecommerce.productservice.entity.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select product from Product product where product.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);

    @Modifying
    @Query("update Product product set product.quantity = product.quantity - :quantity "
            + "where product.id = :id and product.quantity >= :quantity")
    int reserveStock(@Param("id") Long id, @Param("quantity") int quantity);

    @Modifying
    @Query("update Product product set product.quantity = product.quantity + :quantity "
            + "where product.id = :id")
    int releaseStock(@Param("id") Long id, @Param("quantity") int quantity);
}
