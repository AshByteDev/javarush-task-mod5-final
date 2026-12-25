package ru.javarush.taskmanager.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.javarush.taskmanager.dto.AuthResponse;
import ru.javarush.taskmanager.dto.LoginRequest;
import ru.javarush.taskmanager.dto.RegisterRequest;
import ru.javarush.taskmanager.entity.User;
import ru.javarush.taskmanager.exception.UserAlreadyExistsException;
import ru.javarush.taskmanager.repository.UserRepository;
import ru.javarush.taskmanager.security.JwtService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthService authService;

    @Test
    void registerCreatesUserAndReturnsToken() {
        RegisterRequest request = new RegisterRequest("ivan", "ivan@example.com", "secret123");
        when(userRepository.existsByUsername("ivan")).thenReturn(false);
        when(userRepository.existsByEmail("ivan@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed-password");
        when(jwtService.generateToken(any(UserDetails.class))).thenReturn("jwt-token");

        AuthResponse response = authService.register(request);

        assertEquals("jwt-token", response.token());
        assertEquals("ivan", response.username());
        assertEquals("USER", response.role());
        verify(userRepository).save(any(User.class));
    }

    @Test
    void registerThrowsWhenUsernameAlreadyExists() {
        RegisterRequest request = new RegisterRequest("ivan", "ivan@example.com", "secret123");
        when(userRepository.existsByUsername("ivan")).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () -> authService.register(request));
    }

    @Test
    void registerThrowsWhenEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest("ivan", "ivan@example.com", "secret123");
        when(userRepository.existsByUsername("ivan")).thenReturn(false);
        when(userRepository.existsByEmail("ivan@example.com")).thenReturn(true);

        assertThrows(UserAlreadyExistsException.class, () -> authService.register(request));
    }

    @Test
    void loginAuthenticatesAndReturnsToken() {
        LoginRequest request = new LoginRequest("student", "student123");
        UserDetails userDetails = new org.springframework.security.core.userdetails.User(
                "student", "hashed", List.of(() -> "ROLE_USER")
        );
        Authentication auth = new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class))).thenReturn(auth);
        when(jwtService.generateToken(userDetails)).thenReturn("login-token");

        AuthResponse response = authService.login(request);

        assertEquals("login-token", response.token());
        assertEquals("student", response.username());
        assertEquals("USER", response.role());
    }
}
