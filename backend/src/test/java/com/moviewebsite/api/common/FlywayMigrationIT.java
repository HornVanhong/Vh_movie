package com.moviewebsite.api.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Verifies Flyway V1–V5 and Hibernate schema validation on PostgreSQL 16 (TC-002), and that V5
 * upgrades a populated V4 database safely with its CHECK constraints enforced (TC-091).
 */
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class FlywayMigrationIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @Test
    void migrationsAppliedAndTablesExist() {
        // Context start-up already proved ddl-auto=validate passes against V5.
        assertThat(flyway.info().applied()).hasSize(5);

        Integer tableCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_name IN ('users', 'refresh_tokens', 'watchlist_items', 'reviews', 'admin_audit_log')
                """,
                Integer.class);
        assertThat(tableCount).isEqualTo(5);
    }

    @Test
    void v5UpgradesPopulatedV4DatabaseAndEnforcesConstraints_TC091() {
        String schema = "tc091";
        Flyway scoped = Flyway.configure()
                .dataSource(dataSource)
                .schemas(schema)
                .locations("classpath:db/migration")
                .target("4")
                .load();
        scoped.migrate();

        UUID userId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO tc091.users (id, email, display_name, password_hash) VALUES (?, ?, ?, ?)",
                userId, "v4user@example.com", "V4 User", "$2a$12$placeholderhashplaceholderhashplaceholderhash");
        jdbcTemplate.update(
                "INSERT INTO tc091.reviews (id, user_id, tmdb_movie_id, rating, content) VALUES (?, ?, ?, ?, ?)",
                reviewId, userId, 550L, (short) 4, "Kept through the upgrade");

        Flyway.configure()
                .dataSource(dataSource)
                .schemas(schema)
                .locations("classpath:db/migration")
                .load()
                .migrate();

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "SELECT visibility, hidden_at, hidden_by_user_id, content FROM tc091.reviews WHERE id = ?",
                reviewId);
        assertThat(row.get("visibility")).isEqualTo("VISIBLE");
        assertThat(row.get("hidden_at")).isNull();
        assertThat(row.get("hidden_by_user_id")).isNull();
        assertThat(row.get("content")).isEqualTo("Kept through the upgrade");

        assertThatThrownBy(() -> jdbcTemplate.update(
                        "UPDATE tc091.reviews SET visibility = 'GONE' WHERE id = ?", reviewId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_reviews_visibility");

        assertThatThrownBy(() -> jdbcTemplate.update(
                        "UPDATE tc091.reviews SET visibility = 'HIDDEN' WHERE id = ?", reviewId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_reviews_hidden_at");

        assertThatThrownBy(() -> jdbcTemplate.update(
                        """
                        INSERT INTO tc091.admin_audit_log (id, actor_id, action, target_type, target_id, reason)
                        VALUES (?, ?, 'DROP_EVERYTHING', 'USER', ?, 'x')
                        """,
                        UUID.randomUUID(), userId, userId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_audit_action");

        assertThatThrownBy(() -> jdbcTemplate.update(
                        """
                        INSERT INTO tc091.admin_audit_log (id, actor_id, action, target_type, target_id)
                        VALUES (?, ?, 'USER_SUSPENDED', 'USER', ?)
                        """,
                        UUID.randomUUID(), userId, userId))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_audit_reason");

        // A system-actor bootstrap entry without a reason is allowed.
        jdbcTemplate.update(
                """
                INSERT INTO tc091.admin_audit_log (id, action, target_type, target_id, before_state, after_state)
                VALUES (?, 'ADMIN_BOOTSTRAPPED', 'USER', ?, 'USER', 'ADMIN')
                """,
                UUID.randomUUID(), userId);
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM tc091.admin_audit_log", Integer.class))
                .isEqualTo(1);
    }
}
