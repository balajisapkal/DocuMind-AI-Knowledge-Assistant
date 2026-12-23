package com.documind.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.documind.entity.User;
import com.documind.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Runs through the real security filters, services and an in-memory database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthApiTest {

    /** Does not exist, so 404 proves that authentication succeeded. */
    private static final String PROTECTED_PATH = "/api/missing";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository users;

    @BeforeEach
    void setUp() {
        users.deleteAll();
    }

    @Test
    void register_validRequest_returnsTokenAndStoresOnlyAHash() throws Exception {
        register("Asha", "Asha@example.com", "password1")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andExpect(jsonPath("$.user.id").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value("asha@example.com"))
                .andExpect(content().string(not(containsString("assword"))));

        User saved = users.findByEmail("asha@example.com").orElseThrow();
        assertThat(saved.getPasswordHash()).startsWith("$2").doesNotContain("password1");
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void register_sameEmailInOtherCase_returns409() throws Exception {
        register("Asha", "asha@example.com", "password1");

        register("Other", "ASHA@example.com", "password2")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }

    @ParameterizedTest
    @CsvSource({
            "' ', asha@example.com, password1, name",
            "Asha, not-an-email, password1, email",
            "Asha, asha@example.com, short, password"
    })
    void register_invalidField_returns400(String name, String email, String password, String field) throws Exception {
        register(name, email, password)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.length()").value(1))
                .andExpect(jsonPath("$.fieldErrors[0].field").value(field));
    }

    @Test
    void register_passwordOver72Bytes_returns400() throws Exception {
        // 25 characters of 3 bytes each
        register("Asha", "asha@example.com", "अ".repeat(25))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].message").value("Password is too long."));
    }

    @Test
    void login_correctCredentials_returnsTokenThatOpensProtectedPaths() throws Exception {
        register("Asha", "asha@example.com", "password1");

        String body = login("asha@example.com", "password1")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(body).get("token").asText();

        mockMvc.perform(get(PROTECTED_PATH).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @CsvSource({"asha@example.com, wrong-password", "nobody@example.com, password1"})
    void login_wrongCredentials_returnsTheSame401(String email, String password) throws Exception {
        register("Asha", "asha@example.com", "password1");

        login(email, password)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Email or password is incorrect."));
    }

    @Test
    void login_overlongPassword_returns401() throws Exception {
        register("Asha", "asha@example.com", "password1");

        login("asha@example.com", "x".repeat(200)).andExpect(status().isUnauthorized());
    }

    @Test
    void login_emptyFields_returns400() throws Exception {
        login("", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
    }

    @Test
    void protectedPath_withoutToken_returns401InSharedFormat() throws Exception {
        mockMvc.perform(get(PROTECTED_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "garbage",
            // {"alg":"none"} with a subject and no signature
            "eyJhbGciOiJub25lIn0.eyJpc3MiOiJkb2N1bWluZCIsInN1YiI6IjEifQ."
    })
    void protectedPath_withForgedToken_returns401(String token) throws Exception {
        mockMvc.perform(get(PROTECTED_PATH).header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void cors_allowsOnlyTheConfiguredOrigin() throws Exception {
        preflight("http://localhost:5173")
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        preflight("https://evil.example").andExpect(status().isForbidden());
    }

    private ResultActions preflight(String origin) throws Exception {
        return mockMvc.perform(options("/api/auth/login")
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "POST"));
    }

    private ResultActions register(String name, String email, String password) throws Exception {
        return postJson("/api/auth/register", Map.of("name", name, "email", email, "password", password));
    }

    private ResultActions login(String email, String password) throws Exception {
        return postJson("/api/auth/login", Map.of("email", email, "password", password));
    }

    private ResultActions postJson(String path, Map<String, String> body) throws Exception {
        return mockMvc.perform(post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }
}
