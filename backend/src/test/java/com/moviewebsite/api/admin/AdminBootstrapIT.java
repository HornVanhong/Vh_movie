package com.moviewebsite.api.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.moviewebsite.api.admin.bootstrap.AdminBootstrapRunner;
import com.moviewebsite.api.admin.bootstrap.AdminBootstrapService;
import com.moviewebsite.api.support.AdminIntegrationTestBase;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** FR-017 / FR-027: startup promotion of an existing account, exactly once (TC-070). */
class AdminBootstrapIT extends AdminIntegrationTestBase {

    @Autowired
    private AdminBootstrapService bootstrapService;

    @Test
    void promotesNormalizedEmailOnceAndIsIdempotent_TC070() throws Exception {
        auth.register("ann@example.com", "Ann");
        UUID ann = userId("ann@example.com");
        AdminBootstrapRunner runner = new AdminBootstrapRunner(bootstrapService, "  Ann@Example.com ");

        runner.run(null);

        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, ann)).isEqualTo("ADMIN");
        Map<String, Object> entry = jdbc.queryForMap("SELECT * FROM admin_audit_log");
        assertThat(entry.get("action")).isEqualTo("ADMIN_BOOTSTRAPPED");
        assertThat(entry.get("actor_id")).isNull();
        assertThat(entry.get("target_type")).isEqualTo("USER");
        assertThat(entry.get("target_id")).isEqualTo(ann);
        assertThat(entry.get("reason")).isNull();
        assertThat(entry.get("before_state")).isEqualTo("USER");
        assertThat(entry.get("after_state")).isEqualTo("ADMIN");

        runner.run(null);

        assertThat(jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, ann)).isEqualTo("ADMIN");
        assertThat(auditCount()).isEqualTo(1);
    }
}
