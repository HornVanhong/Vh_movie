package com.moviewebsite.api.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.auth.security.AuthCookieService;
import jakarta.servlet.http.Cookie;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Shared MockMvc helpers for registering, signing in, and sending cookie + CSRF authenticated requests. */
public final class AuthTestClient {

    public static final String PASSWORD = "Password123!";

    private final MockMvc mockMvc;

    public AuthTestClient(MockMvc mockMvc) {
        this.mockMvc = mockMvc;
    }

    /** Signed-in browser state: access + refresh cookies and the CSRF token. */
    public record Session(String accessToken, String refreshToken, String csrfToken) {

        /** Applies the session cookies and the matching {@code X-CSRF-TOKEN} header. */
        public MockHttpServletRequestBuilder apply(MockHttpServletRequestBuilder builder) {
            return builder
                    .cookie(
                            new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, accessToken),
                            new Cookie(AuthCookieService.REFRESH_COOKIE_NAME, refreshToken),
                            new Cookie("XSRF-TOKEN", csrfToken))
                    .header("X-CSRF-TOKEN", csrfToken);
        }
    }

    public void register(String email, String displayName) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","displayName":"%s","password":"%s"}
                                """.formatted(email, displayName, PASSWORD)))
                .andExpect(status().isCreated());
    }

    public Session login(String email) throws Exception {
        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();
        String csrf = cookieValue(csrfRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE), "XSRF-TOKEN");

        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(email)))
                .andExpect(status().isOk())
                .andReturn();
        List<String> cookies = loginRes.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        return new Session(
                cookieValue(cookies, AuthCookieService.ACCESS_COOKIE_NAME),
                cookieValue(cookies, AuthCookieService.REFRESH_COOKIE_NAME),
                csrf);
    }

    public Session registerAndLogin(String email, String displayName) throws Exception {
        register(email, displayName);
        return login(email);
    }

    public static String loginJson(String email) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD);
    }

    public static String cookieValue(List<String> setCookieHeaders, String name) {
        return setCookieHeaders.stream()
                .filter(h -> h.startsWith(name + "="))
                .findFirst()
                .map(h -> h.substring((name + "=").length()).split(";", 2)[0])
                .orElseThrow(() -> new AssertionError("Missing Set-Cookie for " + name));
    }
}
