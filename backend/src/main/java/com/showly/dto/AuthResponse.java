package com.showly.dto;

import com.showly.model.User;

public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds,
                           String userId, String name, String email, User.Role role) {
}
