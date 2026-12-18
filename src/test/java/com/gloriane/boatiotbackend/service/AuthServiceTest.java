package com.gloriane.boatiotbackend.service;

import com.gloriane.boatiotbackend.dto.LoginRequest;
import com.gloriane.boatiotbackend.dto.LoginResponse;
import com.gloriane.boatiotbackend.entity.AppUser;
import com.gloriane.boatiotbackend.entity.Role;
import com.gloriane.boatiotbackend.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository users;
    @Mock PasswordEncoder encoder;
    @Mock JwtService jwt;
    @InjectMocks AuthService service;

    private AppUser admin() {
        AppUser user = new AppUser();
        user.setUsername("admin");
        user.setPassword("hashed");
        user.setRole(Role.ADMIN);
        return user;
    }

    @Test
    void login_withCorrectPassword_returnsToken() {
        when(users.findByUsername("admin")).thenReturn(Optional.of(admin()));
        when(encoder.matches("admin123", "hashed")).thenReturn(true);
        when(jwt.generateToken("admin", Role.ADMIN)).thenReturn("token-123");

        LoginResponse result = service.login(new LoginRequest("admin", "admin123"));

        assertEquals("token-123", result.token());
        assertEquals("admin", result.username());
        assertEquals(Role.ADMIN, result.role());
    }

    @Test
    void login_withWrongPassword_throwsBadCredentials() {
        when(users.findByUsername("admin")).thenReturn(Optional.of(admin()));
        when(encoder.matches("wrong", "hashed")).thenReturn(false);

        assertThrows(
                BadCredentialsException.class,
                () -> service.login(new LoginRequest("admin", "wrong"))
        );
    }

    @Test
    void login_withUnknownUser_throwsBadCredentials() {
        when(users.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThrows(
                BadCredentialsException.class,
                () -> service.login(new LoginRequest("ghost", "x"))
        );
    }
}