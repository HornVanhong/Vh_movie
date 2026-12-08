package com.moviewebsite.api.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.audit.repository.AdminAuditRepository;
import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * TC-087 (FR-027): if the audit entry cannot be saved, the admin change is rolled back.
 * The repository is replaced by a mock whose {@code save} throws; {@code AuditLogService} and the
 * admin services are real, so the failure happens inside the same transaction as the change.
 */
class AuditAtomicityIT extends AdminIntegrationTestBase {

    @MockitoBean
    private AdminAuditRepository adminAuditRepository;

    @Test
    void failedAuditWriteRollsBackStatusChangeAndTokenRevocation_TC087() throws Exception {
        when(adminAuditRepository.save(any())).thenThrow(new IllegalStateException("audit store down"));
        Session admin = adminSession("atomic.admin@example.com");
        auth.registerAndLogin("atomic.user@example.com", "AtomicUser");
        UUID user = userId("atomic.user@example.com");

        mockMvc.perform(admin.apply(patch("/api/v1/admin/users/" + user + "/status"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SUSPENDED\",\"reason\":\"Spam\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));

        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, user)).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject(
                        "SELECT COUNT(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL", Integer.class, user))
                .isEqualTo(1);

        UUID review = insertReview(user, 550L, 2, "Keep me", false, Instant.now());
        mockMvc.perform(admin.apply(patch("/api/v1/admin/reviews/" + review + "/visibility"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibility\":\"HIDDEN\",\"reason\":\"Abuse\"}"))
                .andExpect(status().isInternalServerError());
        assertThat(jdbc.queryForObject("SELECT visibility FROM reviews WHERE id = ?", String.class, review))
                .isEqualTo("VISIBLE");
        assertThat(auditCount()).isZero();
    }
}
