
package com.ecommerce.userservice.repository;

import com.ecommerce.userservice.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    // Check duplicate email during registration
    boolean existsByEmail(String email);

    // Check duplicate email during user update
    boolean existsByEmailAndIdNot(String email, Long id);
}
