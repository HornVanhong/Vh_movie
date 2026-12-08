package com.moviewebsite.api.common;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.auth.security.JwtAuthenticationFilter;
import com.moviewebsite.api.auth.security.JwtService;
import com.moviewebsite.api.common.error.GlobalExceptionHandler;
import com.moviewebsite.api.config.AppSecurityProperties;
import com.moviewebsite.api.config.SecurityConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import com.moviewebsite.api.user.repository.UserRepository;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Verifies structured JSON error mapping without stack traces (TC-003). */
@WebMvcTest(controllers = GlobalExceptionHandlerTest.StubController.class)
@Import({
    SecurityConfig.class,
    JwtAuthenticationFilter.class,
    JwtService.class,
    GlobalExceptionHandler.class,
    GlobalExceptionHandlerTest.StubController.class
})
@EnableConfigurationProperties(AppSecurityProperties.class)
@ActiveProfiles("test")
class GlobalExceptionHandlerTest {

    /** Required by JwtAuthenticationFilter's stored-state lookup (FR-021). */
    @MockitoBean
    private UserRepository userRepository;

    @Autowired
    private MockMvc mockMvc;

    record SamplePayload(@NotBlank String name) {}

    @RestController
    static class StubController {
        @PostMapping("/api/v1/movies/stub-validate")
        String validate(@Valid @RequestBody SamplePayload payload) {
            return payload.name();
        }
    }

    @Test
    void validationFailureReturnsFieldErrors() throws Exception {
        mockMvc.perform(post("/api/v1/movies/stub-validate")
                        .with(user("tester"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.message", not(containsString("Exception"))));
    }

    @Test
    void malformedJsonReturns400WithoutStackTrace() throws Exception {
        mockMvc.perform(post("/api/v1/movies/stub-validate")
                        .with(user("tester"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{bad-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.message", not(containsString("JsonParseException"))));
    }

    @Test
    void unknownRouteReturnsStructured404() throws Exception {
        mockMvc.perform(get("/api/v1/movies/does-not-exist/subpath"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void unsupportedMethodReturns405NotServerError_TC090() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/v1/movies/stub-validate")
                        .with(user("tester"))
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", org.hamcrest.Matchers.containsString("POST")))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.stackTrace").doesNotExist());
    }
}
