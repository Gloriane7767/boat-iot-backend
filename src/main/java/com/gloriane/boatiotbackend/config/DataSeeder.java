package com.gloriane.boatiotbackend.config;

import com.gloriane.boatiotbackend.entity.AppUser;
import com.gloriane.boatiotbackend.entity.Role;
import com.gloriane.boatiotbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UserRepository users;
    private final PasswordEncoder encoder;

    @Override
    public void run(String... args) {
        createIfMissing("admin", "admin123", Role.ADMIN);
        createIfMissing("viewer", "viewer123", Role.VIEWER);
    }

    private void createIfMissing(String username, String password, Role role) {
        if (users.findByUsername(username).isEmpty()) {
            AppUser u = new AppUser();
            u.setUsername(username);
            u.setPassword(encoder.encode(password));
            u.setRole(role);
            users.save(u);
        }
    }
}