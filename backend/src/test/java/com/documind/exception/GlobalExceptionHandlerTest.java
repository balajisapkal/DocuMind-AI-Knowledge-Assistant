package com.documind.exception;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new FailingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void invalidField_returns400WithFieldMessage() throws Exception {
        postJson("{\"question\": \" \", \"limit\": 1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value("Question must not be empty."))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("question"));
    }

    @Test
    void severalInvalidFields_areAllListed() throws Exception {
        postJson("{\"question\": \"\", \"limit\": 0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(2));
    }

    @Test
    void malformedJson_returns400() throws Exception {
        postJson("{not json").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void wrongParameterType_returns400() throws Exception {
        mockMvc.perform(get("/number").param("value", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void unsupportedMethod_returns405() throws Exception {
        mockMvc.perform(get("/validated"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    void unsupportedContentType_returns415() throws Exception {
        mockMvc.perform(post("/validated").contentType(MediaType.TEXT_PLAIN).content("x"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void apiException_usesItsStatusCodeAndMessage() throws Exception {
        mockMvc.perform(get("/expected"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"))
                .andExpect(jsonPath("$.message").value("Already registered."));
    }

    @Test
    void unexpectedException_hidesInternalDetail() throws Exception {
        mockMvc.perform(get("/crash"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(not(containsString("secret detail"))));
    }

    private org.springframework.test.web.servlet.ResultActions postJson(String body) throws Exception {
        return mockMvc.perform(post("/validated").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    record SampleRequest(
            @NotBlank(message = "Question must not be empty.") String question, @Min(1) int limit) {
    }

    @RestController
    static class FailingController {

        @PostMapping("/validated")
        void validated(@Valid @RequestBody SampleRequest request) {
        }

        @GetMapping("/number")
        void number(@RequestParam("value") int value) {
        }

        @GetMapping("/expected")
        void expected() {
            throw new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "Already registered.");
        }

        @GetMapping("/crash")
        void crash() {
            throw new IllegalStateException("secret detail");
        }
    }
}
