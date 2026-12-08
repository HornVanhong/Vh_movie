package com.moviewebsite.api.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient;
import com.moviewebsite.api.support.AuthTestClient.Session;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** FR-019 / FR-020 / FR-027: admin user search and suspend/reactivate (TC-073–TC-077). */
class AdminUserManagementIT extends AdminIntegrationTestBase {

    @Autowired
    private ObjectMapper objectMapper;

    private Session admin;
    private UUID adminId;

    @BeforeEach
    void signInAdmin() throws Exception {
        admin = adminSession("admin.um@example.com");
        adminId = userId("admin.um@example.com");
    }

    @Test
    void searchMatchesLiterallyCaseInsensitivelyWithFiltersNewestFirst_TC073() throws Exception {
        Instant base = Instant.now().minusSeconds(3600);
        insertUser("ann@example.com", "Ann", "USER", "ACTIVE", base);
        insertUser("bob@example.com", "Bob", "USER", "SUSPENDED", base.plusSeconds(60));
        insertUser("off@example.com", "50%_off", "USER", "ACTIVE", base.plusSeconds(120));

        search(Map.of("q", "ANN")).andExpect(jsonPath("$.items[*].email", contains("ann@example.com")));
        search(Map.of("q", "%")).andExpect(jsonPath("$.items[*].displayName", contains("50%_off")));
        search(Map.of("q", "_off")).andExpect(jsonPath("$.items[*].displayName", contains("50%_off")));
        search(Map.of("q", "   ")).andExpect(jsonPath("$.totalItems").value(4));
        search(Map.of("status", "SUSPENDED")).andExpect(jsonPath("$.items[*].email", contains("bob@example.com")));
        search(Map.of("role", "ADMIN")).andExpect(jsonPath("$.items[*].email", contains("admin.um@example.com")));
        search(Map.of()).andExpect(jsonPath("$.items[*].email", contains(
                "admin.um@example.com", "off@example.com", "bob@example.com", "ann@example.com")));
        search(Map.of("size", "1", "page", "2"))
                .andExpect(jsonPath("$.items[*].email", contains("off@example.com")))
                .andExpect(jsonPath("$.totalItems").value(4))
                .andExpect(jsonPath("$.totalPages").value(4));
    }

    @Test
    void responseHasOnlySafeFieldsAndInvalidParamsAre400_TC074() throws Exception {
        String body = search(Map.of()).andReturn().getResponse().getContentAsString();
        JsonNode item = objectMapper.readTree(body).path("items").get(0);
        List<String> keys = new ArrayList<>();
        item.fieldNames().forEachRemaining(keys::add);
        assertThat(keys).containsExactlyInAnyOrder("id", "email", "displayName", "role", "status", "createdAt");
        assertThat(body).doesNotContain("$2a$").doesNotContain("passwordHash").doesNotContain("token");

        for (Map<String, String> bad : List.of(Map.of("size", "51"), Map.of("page", "0"), Map.of("q", "x".repeat(101)))) {
            search(bad).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
        // Unknown enum values go through the existing type-mismatch handler.
        for (Map<String, String> bad : List.of(Map.of("status", "BANNED"), Map.of("role", "ROOT"))) {
            search(bad).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        }
    }

    @Test
    void suspendRevokesEveryRefreshTokenAndWritesOneAuditEntry_TC075() throws Exception {
        auth.register("victim@example.com", "Victim");
        auth.login("victim@example.com");
        auth.login("victim@example.com");
        UUID victim = userId("victim@example.com");
        assertThat(activeTokens(victim)).isEqualTo(2);

        changeStatus(victim, "SUSPENDED", "Spam reviews")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.email").value("victim@example.com"));

        assertThat(activeTokens(victim)).isZero();
        Map<String, Object> entry = jdbc.queryForMap("SELECT * FROM admin_audit_log");
        assertThat(auditCount()).isEqualTo(1);
        assertThat(entry.get("actor_id")).isEqualTo(adminId);
        assertThat(entry.get("action")).isEqualTo("USER_SUSPENDED");
        assertThat(entry.get("target_type")).isEqualTo("USER");
        assertThat(entry.get("target_id")).isEqualTo(victim);
        assertThat(entry.get("reason")).isEqualTo("Spam reviews");
        assertThat(entry.get("before_state")).isEqualTo("ACTIVE");
        assertThat(entry.get("after_state")).isEqualTo("SUSPENDED");
    }

    @Test
    void reactivateWritesEntryAndUserCanSignInAgain_TC076() throws Exception {
        auth.register("comeback@example.com", "Comeback");
        auth.login("comeback@example.com");
        UUID user = userId("comeback@example.com");
        changeStatus(user, "SUSPENDED", "Cool-off").andExpect(status().isOk());

        changeStatus(user, "ACTIVE", "  Appeal accepted  ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertThat(jdbc.queryForObject(
                        "SELECT reason FROM admin_audit_log WHERE action = 'USER_REACTIVATED'", String.class))
                .isEqualTo("Appeal accepted");
        assertThat(auditCount()).isEqualTo(2);
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(AuthTestClient.loginJson("comeback@example.com")))
                .andExpect(status().isOk());
        // Tokens revoked at suspension stay revoked.
        assertThat(jdbc.queryForObject(
                        "SELECT COUNT(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NOT NULL",
                        Integer.class, user))
                .isEqualTo(1);
    }

    @Test
    void conflictsValidationAndUnknownTargetsChangeNothing_TC077() throws Exception {
        UUID otherAdmin = insertUser("other.admin@example.com", "ADMIN", "ACTIVE");
        UUID suspended = insertUser("already@example.com", "USER", "SUSPENDED");
        UUID active = insertUser("active@example.com", "USER", "ACTIVE");

        changeStatus(adminId, "SUSPENDED", "Oops").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("SELF_STATUS_CHANGE"));
        changeStatus(otherAdmin, "SUSPENDED", "Coup").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ADMIN_TARGET_NOT_ALLOWED"));
        changeStatus(suspended, "SUSPENDED", "Again").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STATUS_UNCHANGED"));
        for (String reason : new String[] {"", "    ", "r".repeat(501)}) {
            changeStatus(active, "SUSPENDED", reason).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
        mockMvc.perform(admin.apply(patch("/api/v1/admin/users/" + active + "/status"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"BANNED\",\"reason\":\"x\"}"))
                .andExpect(status().isBadRequest());
        changeStatus(UUID.randomUUID(), "SUSPENDED", "Ghost").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));

        assertThat(auditCount()).isZero();
        assertThat(jdbc.queryForList("SELECT status FROM users WHERE id IN (?, ?, ?, ?) ORDER BY email",
                        String.class, adminId, otherAdmin, suspended, active))
                .containsExactly("ACTIVE", "ACTIVE", "SUSPENDED", "ACTIVE");
    }

    private ResultActions search(Map<String, String> params) throws Exception {
        var request = get("/api/v1/admin/users");
        params.forEach(request::param);
        return mockMvc.perform(admin.apply(request));
    }

    private ResultActions changeStatus(UUID userId, String status, String reason) throws Exception {
        return mockMvc.perform(admin.apply(patch("/api/v1/admin/users/" + userId + "/status"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", status, "reason", reason))));
    }

    private int activeTokens(UUID userId) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL", Integer.class, userId);
    }
}
