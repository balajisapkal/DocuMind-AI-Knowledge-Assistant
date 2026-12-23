package com.documind.dto;

/** @param expiresIn seconds until the token expires */
public record AuthResponse(String token, long expiresIn, UserResponse user) {
}
