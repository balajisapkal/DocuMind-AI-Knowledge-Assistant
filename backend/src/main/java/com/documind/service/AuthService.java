package com.documind.service;

import com.documind.dto.AuthResponse;
import com.documind.dto.LoginRequest;
import com.documind.dto.RegisterRequest;
import com.documind.dto.UserResponse;
import com.documind.entity.User;
import com.documind.exception.ApiException;
import com.documind.repository.UserRepository;
import com.documind.security.TokenService;
import com.documind.security.TokenService.IssuedToken;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final String unknownUserHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.unknownUserHash = passwordEncoder.encode("no-such-user");
    }

    public AuthResponse register(RegisterRequest request) {
        String email = normalize(request.email());
        if (users.existsByEmail(email)) {
            throw emailTaken(null);
        }
        User user = new User(request.name().strip(), email, passwordEncoder.encode(request.password()));
        try {
            user = users.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // Another request registered the same email after the check above.
            throw emailTaken(ex);
        }
        log.info("Registered user {}", user.getId());
        return respond(user);
    }

    public AuthResponse login(LoginRequest request) {
        Optional<User> user = users.findByEmail(normalize(request.email()));
        // Hash even for unknown emails, so response time does not reveal which ones exist.
        String hash = user.map(User::getPasswordHash).orElse(unknownUserHash);
        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (user.isEmpty() || !matches) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS",
                    "Email or password is incorrect.");
        }
        return respond(user.get());
    }

    private AuthResponse respond(User user) {
        IssuedToken token = tokenService.issue(user.getId());
        return new AuthResponse(token.value(), token.expiresInSeconds(), UserResponse.from(user));
    }

    private static String normalize(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private static ApiException emailTaken(Throwable cause) {
        return new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN",
                "An account with this email already exists.", cause);
    }
}
