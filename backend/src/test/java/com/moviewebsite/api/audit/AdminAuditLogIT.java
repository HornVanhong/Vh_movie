package com.moviewebsite.api.audit;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** FR-028: read-only, filterable audit log (TC-089, TC-090). */
class AdminAuditLogIT extends AdminIntegrationTestBase {

    private Session admin;
    private UUID adminId;
    private UUID otherActor;
    private final UUID userTarget = UUID.randomUUID();
    private final UUID reviewTarget = UUID.randomUUID();
    private UUID newestHidden;

    @BeforeEach
    void seedEntries() throws Exception {
        admin = adminSession("auditor@example.com");
        adminId = userId("auditor@example.com");
        otherActor = UUID.randomUUID();
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        entry(null, "ADMIN_BOOTSTRAPPED", "USER", adminId, null, t0);
        entry(adminId, "USER_SUSPENDED", "USER", userTarget, "Spam", t0.plusSeconds(10));
        entry(adminId, "REVIEW_HIDDEN", "REVIEW", reviewTarget, "Abuse", t0.plusSeconds(20));
        newestHidden = entry(otherActor, "REVIEW_HIDDEN", "REVIEW", UUID.randomUUID(), "Spoilers", t0.plusSeconds(30));
    }

    @Test
    void filtersReturnMatchingEntriesNewestFirst_TC089() throws Exception {
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(4))
                .andExpect(jsonPath("$.items[0].id").value(newestHidden.toString()))
                .andExpect(jsonPath("$.items[3].action").value("ADMIN_BOOTSTRAPPED"))
                .andExpect(jsonPath("$.items[3].actorId").doesNotExist());

        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("action", "REVIEW_HIDDEN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].reason", contains("Spoilers", "Abuse")));

        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log")
                        .param("targetType", "USER").param("targetId", userTarget.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].action").value("USER_SUSPENDED"))
                .andExpect(jsonPath("$.items[0].beforeState").value("ACTIVE"));

        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("actorId", otherActor.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1));

        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("size", "2").param("page", "2")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.items[1].action").value("ADMIN_BOOTSTRAPPED"));

        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("targetId", userTarget.toString())))
                .andExpect(status().isBadRequest());
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("action", "DROP")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("actorId", "bad")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log").param("size", "51")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void writeMethodsAreRefusedWithoutServerErrors_TC090() throws Exception {
        for (var builder : new org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder[] {
                put("/api/v1/admin/audit-log"), patch("/api/v1/admin/audit-log"), delete("/api/v1/admin/audit-log")}) {
            mockMvc.perform(admin.apply(builder))
                    .andExpect(status().isMethodNotAllowed())
                    .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
        }
        mockMvc.perform(admin.apply(get("/api/v1/admin/audit-log/" + newestHidden)))
                .andExpect(status().isNotFound());
        mockMvc.perform(admin.apply(delete("/api/v1/admin/audit-log/" + newestHidden)))
                .andExpect(status().isNotFound());
        Assertions.assertThat(auditCount()).isEqualTo(4);
    }

    private UUID entry(UUID actor, String action, String targetType, UUID target, String reason, Instant at) {
        UUID id = UUID.randomUUID();
        String before = action.equals("ADMIN_BOOTSTRAPPED") ? "USER" : action.startsWith("USER") ? "ACTIVE" : "VISIBLE";
        String after = action.equals("ADMIN_BOOTSTRAPPED") ? "ADMIN" : action.startsWith("USER") ? "SUSPENDED" : "HIDDEN";
        jdbc.update(
                "INSERT INTO admin_audit_log (id, actor_id, action, target_type, target_id, reason, before_state, after_state, created_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                id, actor, action, targetType, target, reason, before, after, Timestamp.from(at));
        return id;
    }
}
