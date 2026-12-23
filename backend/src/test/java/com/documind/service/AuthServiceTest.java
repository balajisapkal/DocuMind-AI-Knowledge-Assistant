package com.documind.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.documind.dto.AuthResponse;
import com.documind.dto.LoginRequest;
import com.documind.dto.RegisterRequest;
import com.documind.entity.User;
import com.documind.exception.ApiException;
import com.documind.repository.UserRepository;
import com.documind.security.TokenService;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final TokenService tokens = mock(TokenService.class);
    private AuthService service;

    @BeforeEach
    void setUp() {
        when(encoder.encode(anyString())).thenAnswer(call -> "hashed:" + call.getArgument(0));
        when(tokens.issue(any())).thenReturn(new TokenService.IssuedToken("token", 3600));
        service = new AuthService(users, encoder, tokens);
    }

    @Test
    void register_newEmail_storesNormalizedUserWithHashedPassword() {
        when(users.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));

        AuthResponse response = service.register(new RegisterRequest(" Asha ", "Asha@Example.COM", "password1"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getName()).isEqualTo("Asha");
        assertThat(saved.getValue().getEmail()).isEqualTo("asha@example.com");
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed:password1");
        assertThat(response.token()).isEqualTo("token");
        assertThat(response.expiresIn()).isEqualTo(3600);
    }

    @Test
    void register_existingEmail_isConflict() {
        when(users.existsByEmail("asha@example.com")).thenReturn(true);

        assertFailure(() -> service.register(new RegisterRequest("Asha", "asha@example.com", "password1")),
                HttpStatus.CONFLICT, "EMAIL_TAKEN");
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void register_emailTakenConcurrently_isConflict() {
        when(users.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicate"));

        assertFailure(() -> service.register(new RegisterRequest("Asha", "asha@example.com", "password1")),
                HttpStatus.CONFLICT, "EMAIL_TAKEN");
    }

    @Test
    void login_correctPassword_returnsToken() {
        when(users.findByEmail("asha@example.com")).thenReturn(Optional.of(asha()));
        when(encoder.matches("password1", "stored-hash")).thenReturn(true);

        AuthResponse response = service.login(new LoginRequest(" ASHA@example.com ", "password1"));

        assertThat(response.token()).isEqualTo("token");
        assertThat(response.user().email()).isEqualTo("asha@example.com");
    }

    @Test
    void login_wrongPassword_isUnauthorized() {
        when(users.findByEmail("asha@example.com")).thenReturn(Optional.of(asha()));

        assertFailure(() -> service.login(new LoginRequest("asha@example.com", "wrong")),
                HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
    }

    @Test
    void login_unknownEmail_failsTheSameWayAndStillHashes() {
        when(encoder.matches(anyString(), anyString())).thenReturn(true);

        assertFailure(() -> service.login(new LoginRequest("nobody@example.com", "password1")),
                HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
        verify(encoder).matches(eq("password1"), anyString());
    }

    private static User asha() {
        return new User("Asha", "asha@example.com", "stored-hash");
    }

    private static void assertFailure(ThrowingCallable call, HttpStatus status, String code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class, ex -> {
            assertThat(ex.getStatus()).isEqualTo(status);
            assertThat(ex.getCode()).isEqualTo(code);
        });
    }
}
