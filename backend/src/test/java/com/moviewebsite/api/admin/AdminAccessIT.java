package com.moviewebsite.api.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.auth.security.AuthCookieService;
import com.moviewebsite.api.auth.security.JwtService;
import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient;
import com.moviewebsite.api.support.AuthTestClient.Session;
import com.moviewebsite.api.support.TestImages;
import com.moviewebsite.api.user.domain.UserRole;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-016 / FR-021 / NFR-002: who may call the admin API (TC-066, TC-067, TC-068, TC-079). */
class AdminAccessIT extends AdminIntegrationTestBase {

    static final List<String> READ_PATHS = List.of(
            "/api/v1/admin/dashboard/summary",
            "/api/v1/admin/users",
            "/api/v1/admin/reviews",
            "/api/v1/admin/audit-log");

    /** Admin writes as (path template, JSON body, target kind); %s is replaced by a real target ID. */
    static final List<String[]> WRITES = List.of(
            new String[] {"/api/v1/admin/users/%s/status", "{\"status\":\"SUSPENDED\",\"reason\":\"Spam\"}", "USER"},
            new String[] {"/api/v1/admin/reviews/%s/visibility", "{\"visibility\":\"HIDDEN\",\"reason\":\"Abuse\"}", "REVIEW"});

    @Autowired
    private JwtService jwtService;

    @Test
    void anonymousGets401OnEveryAdminRead_TC066() throws Exception {
        for (String path : READ_PATHS) {
            mockMvc.perform(get(path))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        }
    }

    @Test
    void activeUserGets403WithoutAdminData_TC067() throws Exception {
        Session user = userSession("plain@example.com");
        for (String path : READ_PATHS) {
            mockMvc.perform(user.apply(get(path)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                    .andExpect(jsonPath("$.items").doesNotExist())
                    .andExpect(jsonPath("$.totalUsers").doesNotExist());
        }
    }

    @Test
    void activeAdminGets200OnEveryAdminRead_TC068() throws Exception {
        Session admin = adminSession("boss@example.com");
        for (String path : READ_PATHS) {
            mockMvc.perform(admin.apply(get(path))).andExpect(status().isOk());
        }
    }

    @Test
    void anonymousGets401OnEveryAdminWrite_TC066() throws Exception {
        Targets target = targets("target.anon@example.com");
        String csrf = csrfToken();
        for (String[] write : WRITES) {
            mockMvc.perform(patch(write[0].formatted(target.idFor(write[2])))
                            .cookie(new Cookie("XSRF-TOKEN", csrf))
                            .header("X-CSRF-TOKEN", csrf)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(write[1]))
                    .andExpect(status().isUnauthorized());
        }
        assertTargetUntouched(target);
    }

    @Test
    void activeUserGets403OnEveryAdminWriteAndNothingChanges_TC067() throws Exception {
        Session user = userSession("plain.writer@example.com");
        Targets target = targets("target.user@example.com");
        for (String[] write : WRITES) {
            mockMvc.perform(user.apply(patch(write[0].formatted(target.idFor(write[2]))))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(write[1]))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        assertTargetUntouched(target);
    }

    @Test
    void adminWriteWithoutValidCsrfIs403AndNothingChanges_TC069() throws Exception {
        Session admin = adminSession("csrf.admin@example.com");
        Targets target = targets("target.csrf@example.com");
        for (String[] write : WRITES) {
            String path = write[0].formatted(target.idFor(write[2]));
            // No header at all.
            mockMvc.perform(patch(path)
                            .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, admin.accessToken()),
                                    new Cookie("XSRF-TOKEN", admin.csrfToken()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(write[1]))
                    .andExpect(status().isForbidden());
            // Wrong header value.
            mockMvc.perform(patch(path)
                            .cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, admin.accessToken()),
                                    new Cookie("XSRF-TOKEN", admin.csrfToken()))
                            .header("X-CSRF-TOKEN", "wrong-token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(write[1]))
                    .andExpect(status().isForbidden());
        }
        assertTargetUntouched(target);
    }

    @Test
    void storedRoleDecidesNotTheTokenClaim_TC079() throws Exception {
        // Stored USER, token claims ADMIN -> 403.
        userSession("claims.admin@example.com");
        String forgedClaim = jwtService.generateAccessToken(userId("claims.admin@example.com"), UserRole.ADMIN);
        mockMvc.perform(withAccess(get("/api/v1/admin/audit-log"), forgedClaim))
                .andExpect(status().isForbidden());

        // Stored ADMIN, token claims USER (promoted mid-session) -> 200.
        Session promoted = userSession("promoted@example.com");
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE email = ?", "promoted@example.com");
        mockMvc.perform(withAccess(get("/api/v1/admin/audit-log"), promoted.accessToken()))
                .andExpect(status().isOk());

        // Stored ADMIN but SUSPENDED -> anonymous -> 401.
        jdbc.update("UPDATE users SET status = 'SUSPENDED' WHERE email = ?", "promoted@example.com");
        mockMvc.perform(withAccess(get("/api/v1/admin/audit-log"), promoted.accessToken()))
                .andExpect(status().isUnauthorized());
    }

    /** Every catalogue admin write, for one target entry (TC-104). */
    private List<MockHttpServletRequestBuilder> catalogueWrites(UUID movie) {
        String base = "/api/v1/admin/movies";
        return List.of(
                post(base).contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Sneaky\"}"),
                put(base + "/" + movie).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Changed\",\"version\":0}"),
                imageUpload(movie, "backdrop", TestImages.jpeg(20, 20), "image/jpeg", "true", null),
                delete(base + "/" + movie + "/images/poster"),
                patch(base + "/" + movie + "/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PUBLISHED\",\"reason\":\"x\",\"version\":0}"),
                delete(base + "/" + movie).contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"x\"}"));
    }

    @Test
    void catalogueAdminEndpointsRefuseAnonymousUsersAndMissingCsrf_TC104() throws Exception {
        UUID movie = insertCatalogueMovie("Guarded", "DRAFT");
        insertCatalogueImage(movie, "POSTER");
        List<String> reads = List.of("/api/v1/admin/movies", "/api/v1/admin/movies/" + movie);
        String csrf = csrfToken();

        for (String path : reads) {
            mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
        for (MockHttpServletRequestBuilder write : catalogueWrites(movie)) {
            mockMvc.perform(write.cookie(new Cookie("XSRF-TOKEN", csrf)).header("X-CSRF-TOKEN", csrf))
                    .andExpect(status().isUnauthorized());
        }

        Session user = userSession("catalogue.user@example.com");
        for (String path : reads) {
            mockMvc.perform(user.apply(get(path)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                    .andExpect(jsonPath("$.items").doesNotExist())
                    .andExpect(jsonPath("$.title").doesNotExist());
        }
        for (MockHttpServletRequestBuilder write : catalogueWrites(movie)) {
            mockMvc.perform(user.apply(write))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }

        Session admin = adminSession("catalogue.csrf@example.com");
        for (MockHttpServletRequestBuilder write : catalogueWrites(movie)) {
            mockMvc.perform(write.cookie(
                            new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, admin.accessToken()),
                            new Cookie("XSRF-TOKEN", admin.csrfToken())))
                    .andExpect(status().isForbidden());
        }
        for (MockHttpServletRequestBuilder write : catalogueWrites(movie)) {
            mockMvc.perform(write.cookie(
                            new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, admin.accessToken()),
                            new Cookie("XSRF-TOKEN", admin.csrfToken()))
                            .header("X-CSRF-TOKEN", "wrong-token"))
                    .andExpect(status().isForbidden());
        }

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM catalogue_movies", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForMap("SELECT title, status, version FROM catalogue_movies WHERE id = ?", movie))
                .containsEntry("title", "Guarded").containsEntry("status", "DRAFT").containsEntry("version", 0L);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM catalogue_movie_images", Integer.class)).isEqualTo(1);
        assertThat(auditCount()).isZero();
        // Sanity check: the same admin with a valid token can read.
        mockMvc.perform(admin.apply(get("/api/v1/admin/movies/" + movie))).andExpect(status().isOk());
    }

    private record Targets(UUID user, UUID review) {
        UUID idFor(String kind) {
            return kind.equals("USER") ? user : review;
        }
    }

    private Targets targets(String email) {
        UUID user = insertUser(email, "USER", "ACTIVE");
        return new Targets(user, insertReview(user, 550L, 2, "target", false, java.time.Instant.now()));
    }

    private void assertTargetUntouched(Targets target) {
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, target.user()))
                .isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("SELECT visibility FROM reviews WHERE id = ?", String.class, target.review()))
                .isEqualTo("VISIBLE");
        assertThat(auditCount()).isZero();
    }

    private String csrfToken() throws Exception {
        return AuthTestClient.cookieValue(
                mockMvc.perform(get("/api/v1/auth/csrf")).andReturn().getResponse().getHeaders(HttpHeaders.SET_COOKIE),
                "XSRF-TOKEN");
    }

    private static MockHttpServletRequestBuilder withAccess(MockHttpServletRequestBuilder b, String token) {
        return b.cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, token));
    }
}
