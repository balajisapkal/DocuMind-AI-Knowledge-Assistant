package com.documind.dto;

import com.documind.validation.MaxUtf8Bytes;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Name must not be empty.")
        @Size(max = 100, message = "Name must be at most 100 characters.")
        String name,

        @NotBlank(message = "Email must not be empty.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 255, message = "Email must be at most 255 characters.")
        String email,

        @NotBlank(message = "Password must not be empty.")
        @Size(min = 8, message = "Password must be at least 8 characters.")
        @MaxUtf8Bytes(value = 72, message = "Password is too long.")
        String password) {

    /** Keeps the password out of logs. */
    @Override
    public String toString() {
        return "RegisterRequest[]";
    }
}
