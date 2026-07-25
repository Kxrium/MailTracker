package com.jkuat.maildelivery.config;

import com.jkuat.maildelivery.model.User;
import com.jkuat.maildelivery.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserService userService;

    // Seed admin account for local/dev use only. Override via env vars so no
    // real credentials ever need to live in source control.
    private static final String ADMIN_EMAIL =
            System.getenv().getOrDefault("SEED_ADMIN_EMAIL", "admin@example.com");
    private static final String ADMIN_PASSWORD =
            System.getenv().getOrDefault("SEED_ADMIN_PASSWORD", "ChangeMe123!");
    private static final String ADMIN_PHONE =
            System.getenv().getOrDefault("SEED_ADMIN_PHONE", "+254700000000");

    @Override
    public void run(String... args) throws Exception {
        if (userService.findByEmail(ADMIN_EMAIL).isEmpty()) {
            userService.registerUser(
                "Admin",
                ADMIN_EMAIL,
                ADMIN_PHONE,
                ADMIN_PASSWORD,
                User.Role.REGISTRY_STAFF
            );
            System.out.println("Admin user created — change the default password immediately.");
        }
    }
}