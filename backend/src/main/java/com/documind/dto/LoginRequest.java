package com.documind.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "Email must not be empty.") String email,
        @NotBlank(message = "Password must not be empty.") String password) {

    /** Keeps the password out of logs. */
    @Override
    public String toString() {
        return "LoginRequest[]";
    }
}
