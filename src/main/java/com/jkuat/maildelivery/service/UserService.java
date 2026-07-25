package com.jkuat.maildelivery.service;

import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Register a web app user: REGISTRY_STAFF, RECIPIENT_STAFF, or COURIER.
     * All three require a real password and can log into the system.
     * RECIPIENT (package addressee) must use registerRecipient() instead.
     */
    public User registerUser(String fullName, String email,
                              String phoneNumber, String password,
                              User.Role role) {

        if (role == User.Role.RECIPIENT) {
            throw new RuntimeException(
                "Use 'Register Recipient' to add package addressees. " +
                "They do not log in — they receive an OTP via SMS.");
        }

        phoneNumber = normalisePhone(phoneNumber);

        if (userRepository.existsByEmail(email)) {
            throw new RuntimeException("Email already registered: " + email);
        }

        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhoneNumber(phoneNumber);
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setRole(role);
        user.setStatus(User.UserStatus.ACTIVE);
        return userRepository.save(user);
    }

    /**
     * Register a package recipient (addressee).
     * Recipients never log in — stored with an unusable password hash.
     * They confirm collection via SMS OTP only.
     */
    public User registerRecipient(String fullName, String email,
                                   String phoneNumber) {

        phoneNumber = normalisePhone(phoneNumber);

        if (userRepository.existsByEmail(email)) {
            throw new RuntimeException("Email already registered: " + email);
        }

        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPhoneNumber(phoneNumber);
        user.setPasswordHash("{noop}!RECIPIENT-" + UUID.randomUUID());
        user.setRole(User.Role.RECIPIENT);
        user.setStatus(User.UserStatus.ACTIVE);
        return userRepository.save(user);
    }

    private String normalisePhone(String phoneNumber) {
        if (phoneNumber != null && phoneNumber.startsWith("0")) {
            return "+254" + phoneNumber.substring(1);
        }
        return phoneNumber;
    }

    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User getUserById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() ->
                    new RuntimeException("User not found with id: " + id));
    }

    public User updateUserStatus(Long userId, User.UserStatus status) {
        User user = getUserById(userId);
        user.setStatus(status);
        return userRepository.save(user);
    }

    /**
     * Returns a designated system account for automated audit log entries.
     * Falls back to the first REGISTRY_STAFF user if no system account exists.
     */
    public User getSystemUser() {
        return userRepository.findByEmail("system@jkuat.ac.ke")
                .orElseGet(() -> getAllUsers().stream()
                        .filter(u -> u.getRole() == User.Role.REGISTRY_STAFF)
                        .findFirst()
                        .orElseThrow(() ->
                            new RuntimeException("No system or registry staff user found")));
    }
}
