package com.showly.service;

import com.showly.dto.AuthResponse;
import com.showly.dto.LoginRequest;
import com.showly.dto.RegisterRequest;
import com.showly.exception.DuplicateEmailException;
import com.showly.exception.InvalidCredentialsException;
import com.showly.model.User;
import com.showly.repository.UserRepository;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthResponse register(RegisterRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException();
        }
        User user = userRepository.save(new User(null, request.name().trim(), normalizedEmail,
                passwordEncoder.encode(request.password()), User.Role.USER));
        log.info("Registered Showly account {}", user.getId());
        return toResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .filter(existing -> passwordEncoder.matches(request.password(), existing.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);
        return toResponse(user);
    }

    private AuthResponse toResponse(User user) {
        return new AuthResponse(jwtService.generateToken(user), "Bearer",
                jwtService.getExpirationSeconds(), user.getId(), user.getName(),
                user.getEmail(), user.getRole());
    }
}
