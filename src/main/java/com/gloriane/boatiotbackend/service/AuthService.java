package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.LoginRequest;
import com.gloriane.boatiotbackend.dto.LoginResponse;
import com.gloriane.boatiotbackend.entity.AppUser;
import com.gloriane.boatiotbackend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public LoginResponse login(LoginRequest req) {
        AppUser user = users.findByUsername(req.username())
                .filter(u -> encoder.matches(req.password(), u.getPassword()))
                .orElseThrow(() -> new BadCredentialsException("Invalid username or password"));
        return new LoginResponse(
                jwt.generateToken(user.getUsername(), user.getRole()),
                user.getUsername(),
                user.getRole());
    }
}
