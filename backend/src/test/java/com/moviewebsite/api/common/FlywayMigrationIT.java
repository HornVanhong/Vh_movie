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
 * Verifies Flyway V1–V6 and Hibernate schema validation on PostgreSQL 16 (TC-002), that V5
 * upgrades a populated V4 database safely with its CHECK constraints enforced (TC-091), and that V6
 * upgrades a populated V5 database with the catalogue constraints enforced (TC-126).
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
        // Context start-up already proved ddl-auto=validate passes against V6.
        assertThat(flyway.info().applied()).hasSize(6);

        Integer tableCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_name IN ('users', 'refresh_tokens', 'watchlist_items', 'reviews', 'admin_audit_log',
                                     'catalogue_movies', 'catalogue_movie_genres', 'catalogue_movie_images',
                                     'catalogue_image_data')
                """,
                Integer.class);
        assertThat(tableCount).isEqualTo(9);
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

    @Test
    void v6UpgradesPopulatedV5DatabaseAndEnforcesCatalogueConstraints_TC126() {
        String schema = "tc126";
        Flyway.configure().dataSource(dataSource).schemas(schema).locations("classpath:db/migration")
                .target("5").load().migrate();

        UUID userId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();
        UUID watchId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO tc126.users (id, email, display_name, password_hash) VALUES (?, ?, ?, ?)",
                userId, "v5user@example.com", "V5 User", "$2a$12$placeholderhashplaceholderhashplaceholderhash");
        jdbcTemplate.update(
                "INSERT INTO tc126.reviews (id, user_id, tmdb_movie_id, rating, content) VALUES (?, ?, 550, 4, 'Kept')",
                reviewId, userId);
        jdbcTemplate.update(
                "INSERT INTO tc126.watchlist_items (id, user_id, tmdb_movie_id, movie_title) VALUES (?, ?, 550, 'Fight Club')",
                watchId, userId);
        jdbcTemplate.update(
                "INSERT INTO tc126.admin_audit_log (id, actor_id, action, target_type, target_id, reason)"
                        + " VALUES (?, ?, 'USER_SUSPENDED', 'USER', ?, 'Spam')",
                UUID.randomUUID(), userId, userId);

        Flyway.configure().dataSource(dataSource).schemas(schema).locations("classpath:db/migration")
                .load().migrate();

        // Existing TMDB rows are untouched.
        assertThat(jdbcTemplate.queryForMap(
                        "SELECT tmdb_movie_id, catalogue_movie_id, content FROM tc126.reviews WHERE id = ?", reviewId))
                .containsEntry("tmdb_movie_id", 550L)
                .containsEntry("content", "Kept");
        assertThat(jdbcTemplate.queryForMap(
                        "SELECT movie_title, catalogue_movie_id FROM tc126.watchlist_items WHERE id = ?", watchId))
                .containsEntry("movie_title", "Fight Club");
        assertThat(jdbcTemplate.queryForObject(
                        "SELECT changed_fields FROM tc126.admin_audit_log", String.class)).isNull();

        UUID movieId = UUID.randomUUID();
        jdbcTemplate.update("INSERT INTO tc126.catalogue_movies (id, title) VALUES (?, 'Night Owl')", movieId);

        // Watchlist and reviews: exactly one movie reference; catalogue rows carry no snapshot.
        expectViolation("chk_watchlist_one_movie",
                "INSERT INTO tc126.watchlist_items (id, user_id, tmdb_movie_id, catalogue_movie_id, movie_title)"
                        + " VALUES (?, ?, 551, ?, 'Both')", UUID.randomUUID(), userId, movieId);
        expectViolation("chk_watchlist_one_movie",
                "INSERT INTO tc126.watchlist_items (id, user_id) VALUES (?, ?)", UUID.randomUUID(), userId);
        expectViolation("chk_watchlist_snapshot",
                "INSERT INTO tc126.watchlist_items (id, user_id, catalogue_movie_id, movie_title) VALUES (?, ?, ?, 'Snap')",
                UUID.randomUUID(), userId, movieId);
        jdbcTemplate.update("INSERT INTO tc126.watchlist_items (id, user_id, catalogue_movie_id) VALUES (?, ?, ?)",
                UUID.randomUUID(), userId, movieId);
        expectViolation("uq_watchlist_user_catalogue",
                "INSERT INTO tc126.watchlist_items (id, user_id, catalogue_movie_id) VALUES (?, ?, ?)",
                UUID.randomUUID(), userId, movieId);
        expectViolation("chk_reviews_one_movie",
                "INSERT INTO tc126.reviews (id, user_id, rating) VALUES (?, ?, 3)", UUID.randomUUID(), userId);
        expectViolation("chk_reviews_one_movie",
                "INSERT INTO tc126.reviews (id, user_id, tmdb_movie_id, catalogue_movie_id, rating) VALUES (?, ?, 1, ?, 3)",
                UUID.randomUUID(), userId, movieId);
        jdbcTemplate.update("INSERT INTO tc126.reviews (id, user_id, catalogue_movie_id, rating) VALUES (?, ?, ?, 5)",
                UUID.randomUUID(), userId, movieId);
        expectViolation("uq_reviews_user_catalogue",
                "INSERT INTO tc126.reviews (id, user_id, catalogue_movie_id, rating) VALUES (?, ?, ?, 2)",
                UUID.randomUUID(), userId, movieId);

        // Catalogue invariants.
        expectViolation("chk_catalogue_status",
                "INSERT INTO tc126.catalogue_movies (id, title, status, first_published_at, published_at)"
                        + " VALUES (?, 'X', 'GONE', NOW(), NOW())", UUID.randomUUID());
        expectViolation("chk_catalogue_trailer",
                "INSERT INTO tc126.catalogue_movies (id, title, trailer_youtube_key) VALUES (?, 'X', 'bad key!!!!')",
                UUID.randomUUID());
        expectViolation("chk_catalogue_first_published",
                "INSERT INTO tc126.catalogue_movies (id, title, status, published_at) VALUES (?, 'X', 'ARCHIVED', NOW())",
                UUID.randomUUID());
        expectViolation("chk_catalogue_title",
                "INSERT INTO tc126.catalogue_movies (id, title) VALUES (?, '   ')", UUID.randomUUID());
        expectViolation("chk_catalogue_genre",
                "INSERT INTO tc126.catalogue_movie_genres (movie_id, genre) VALUES (?, 'POLKA')", movieId);
        String image = "INSERT INTO tc126.catalogue_movie_images (id, movie_id, kind, content_type, width, height,"
                + " byte_size, rights_confirmed) VALUES (?, ?, 'POSTER', 'image/jpeg', ?, 100, 10, ?)";
        expectViolation("chk_catalogue_image_dims", image, UUID.randomUUID(), movieId, 4097, true);
        expectViolation("chk_catalogue_image_rights", image, UUID.randomUUID(), movieId, 100, false);

        // Audit: catalogue create/edit may omit the reason; publish may not; edits need changed_fields.
        UUID adminId = userId;
        jdbcTemplate.update(
                "INSERT INTO tc126.admin_audit_log (id, actor_id, action, target_type, target_id, after_state)"
                        + " VALUES (?, ?, 'MOVIE_CREATED', 'MOVIE', ?, 'DRAFT')", UUID.randomUUID(), adminId, movieId);
        jdbcTemplate.update(
                "INSERT INTO tc126.admin_audit_log (id, actor_id, action, target_type, target_id, changed_fields)"
                        + " VALUES (?, ?, 'MOVIE_UPDATED', 'MOVIE', ?, 'title')", UUID.randomUUID(), adminId, movieId);
        expectViolation("chk_audit_reason",
                "INSERT INTO tc126.admin_audit_log (id, actor_id, action, target_type, target_id)"
                        + " VALUES (?, ?, 'MOVIE_PUBLISHED', 'MOVIE', ?)", UUID.randomUUID(), adminId, movieId);
        expectViolation("chk_audit_changed_fields",
                "INSERT INTO tc126.admin_audit_log (id, actor_id, action, target_type, target_id)"
                        + " VALUES (?, ?, 'MOVIE_UPDATED', 'MOVIE', ?)", UUID.randomUUID(), adminId, movieId);
        expectViolation("chk_audit_changed_fields",
                "INSERT INTO tc126.admin_audit_log (id, actor_id, action, target_type, target_id, reason, changed_fields)"
                        + " VALUES (?, ?, 'MOVIE_ARCHIVED', 'MOVIE', ?, 'Old', 'title')", UUID.randomUUID(), adminId, movieId);
        expectViolation("chk_audit_reason",
                "INSERT INTO tc126.admin_audit_log (id, actor_id, action, target_type, target_id)"
                        + " VALUES (?, ?, 'USER_SUSPENDED', 'USER', ?)", UUID.randomUUID(), adminId, userId);
        expectViolation("chk_audit_target_type",
                "INSERT INTO tc126.admin_audit_log (id, actor_id, action, target_type, target_id, reason)"
                        + " VALUES (?, ?, 'MOVIE_ARCHIVED', 'FILM', ?, 'x')", UUID.randomUUID(), adminId, movieId);
    }

    private void expectViolation(String constraint, String sql, Object... args) {
        assertThatThrownBy(() -> jdbcTemplate.update(sql, args))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }
}
