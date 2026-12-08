package com.moviewebsite.api.admin;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.auth.security.AuthCookieService;
import com.moviewebsite.api.auth.security.JwtService;
import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import com.moviewebsite.api.user.domain.UserRole;
import jakarta.servlet.http.Cookie;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-016 / FR-021 / NFR-002: who may call the admin API (TC-066, TC-067, TC-068, TC-079). */
class AdminAccessIT extends AdminIntegrationTestBase {

    /** Admin read endpoints; write endpoints are covered in AdminWriteAccessIT once they exist. */
    static final List<String> READ_PATHS = List.of(
            "/api/v1/admin/dashboard/summary",
            "/api/v1/admin/audit-log");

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

    private static MockHttpServletRequestBuilder withAccess(MockHttpServletRequestBuilder b, String token) {
        return b.cookie(new Cookie(AuthCookieService.ACCESS_COOKIE_NAME, token));
    }
}
