
package com.ecommerce.userservice.service;

import com.ecommerce.userservice.entity.User;
import com.ecommerce.userservice.repository.UserRepository;
import com.ecommerce.userservice.exception.UserNotFoundException;
import com.ecommerce.userservice.exception.DuplicateEmailException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.List;
import java.util.Set;
import java.util.HashSet;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;

    private final BCryptPasswordEncoder passwordEncoder =
            new BCryptPasswordEncoder();

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // Register a single user
    @Transactional
    public User registerUser(User user) {

        user.setEmail(normalizeEmail(user.getEmail()));

        if (userRepository.existsByEmail(user.getEmail())) {
            throw new DuplicateEmailException(user.getEmail());
        }

        user.setId(null);
        user.setPassword(passwordEncoder.encode(user.getPassword()));

        return userRepository.save(user);
    }

    // Register multiple users (Bulk POST)
    @Transactional
    public List<User> registerUsers(List<User> users) {

        Set<String> emails = new HashSet<>();

        for (User user : users) {

            user.setEmail(normalizeEmail(user.getEmail()));

            // Check duplicate email within the request
            if (!emails.add(user.getEmail())) {
                throw new DuplicateEmailException(user.getEmail());
            }

            // Check duplicate email in the database
            if (userRepository.existsByEmail(user.getEmail())) {
                throw new DuplicateEmailException(user.getEmail());
            }
        }

        // Hash passwords before saving
        for (User user : users) {
            user.setId(null);
            user.setPassword(
                    passwordEncoder.encode(user.getPassword()));
        }

        return userRepository.saveAll(users);
    }

    // Get all users
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    // Get user by ID
    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id));
    }

    // Update an existing user
    @Transactional
    public User updateUser(Long id, User user) {

        User existingUser = getUserById(id);

        String email = normalizeEmail(user.getEmail());

        if (userRepository.existsByEmailAndIdNot(email, id)) {
            throw new DuplicateEmailException(email);
        }

        existingUser.setName(user.getName());
        existingUser.setEmail(email);
        existingUser.setPhone(user.getPhone());
        existingUser.setAddress(user.getAddress());

        existingUser.setPassword(
                passwordEncoder.encode(user.getPassword()));

        return userRepository.save(existingUser);
    }

    // Delete a user
    @Transactional
    public void deleteUser(Long id) {

        User user = getUserById(id);
        userRepository.delete(user);
    }

    // Normalize email addresses
    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
