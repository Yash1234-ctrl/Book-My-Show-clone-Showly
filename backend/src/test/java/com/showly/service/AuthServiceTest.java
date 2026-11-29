package com.showly.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.showly.dto.LoginRequest;
import com.showly.dto.RegisterRequest;
import com.showly.exception.DuplicateEmailException;
import com.showly.exception.InvalidCredentialsException;
import com.showly.model.User;
import com.showly.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class AuthServiceTest {

    private UserRepository userRepository;
    private JwtService jwtService;
    private AuthService authService;
    private BCryptPasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        jwtService = mock(JwtService.class);
        passwordEncoder = new BCryptPasswordEncoder();
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
        when(jwtService.generateToken(any())).thenReturn("signed-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);
    }

    @Test
    void registerHashesPasswordAndAlwaysAssignsUserRole() {
        when(userRepository.existsByEmailIgnoreCase("person@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId("user-1");
            return saved;
        });

        var response = authService.register(
                new RegisterRequest("Person", " Person@Example.com ", "long-enough-password"));

        var captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getPasswordHash()).isNotEqualTo("long-enough-password");
        assertThat(passwordEncoder.matches("long-enough-password", captor.getValue().getPasswordHash())).isTrue();
        assertThat(captor.getValue().getRole()).isEqualTo(User.Role.USER);
        assertThat(captor.getValue().getEmail()).isEqualTo("person@example.com");
        assertThat(response.accessToken()).isEqualTo("signed-token");
    }

    @Test
    void registerRejectsAnExistingEmail() {
        when(userRepository.existsByEmailIgnoreCase("person@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Person", "person@example.com", "long-enough-password")))
                .isInstanceOf(DuplicateEmailException.class);
    }

    @Test
    void loginReturnsTokenForMatchingPassword() {
        String hash = passwordEncoder.encode("long-enough-password");
        when(userRepository.findByEmailIgnoreCase("person@example.com"))
                .thenReturn(java.util.Optional.of(new User("user-1", "Person", "person@example.com",
                        hash, User.Role.USER)));

        var response = authService.login(new LoginRequest("person@example.com", "long-enough-password"));

        assertThat(response.accessToken()).isEqualTo("signed-token");
    }

    @Test
    void loginDoesNotRevealWhetherEmailExistsOrPasswordIsWrong() {
        when(userRepository.findByEmailIgnoreCase("person@example.com"))
                .thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> authService.login(
                new LoginRequest("person@example.com", "long-enough-password")))
                .isInstanceOf(InvalidCredentialsException.class);
    }
}
