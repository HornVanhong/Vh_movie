package com.moviewebsite.api.support;

import com.moviewebsite.api.support.AuthTestClient.Session;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Shared base for SPEC-006 admin integration tests: one PostgreSQL 16 container for all
 * subclasses (singleton pattern, so the Spring context is cached too), a clean database per test,
 * and fast JDBC seeding helpers.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AdminIntegrationTestBase {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    /** BCrypt-shaped placeholder for JDBC-seeded users that never sign in. */
    private static final String UNUSABLE_HASH = "$2a$12$abcdefghijklmnopqrstuuJ0Zc8Qm0b4gq1o9lEwz2B6q9Y8m5f1K";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbc;

    protected AuthTestClient auth;

    @BeforeEach
    void cleanDatabase() {
        jdbc.update("DELETE FROM admin_audit_log");
        jdbc.update("DELETE FROM reviews");
        jdbc.update("DELETE FROM watchlist_items");
        jdbc.update("DELETE FROM catalogue_movies");
        jdbc.update("DELETE FROM refresh_tokens");
        jdbc.update("DELETE FROM users");
        auth = new AuthTestClient(mockMvc);
    }

    /** Registers through the API, promotes in the database, then signs in. */
    protected Session adminSession(String email) throws Exception {
        auth.register(email, "Admin " + email.substring(0, email.indexOf('@')));
        jdbc.update("UPDATE users SET role = 'ADMIN' WHERE email = ?", email);
        return auth.login(email);
    }

    protected Session userSession(String email) throws Exception {
        return auth.registerAndLogin(email, "User " + email.substring(0, email.indexOf('@')));
    }

    protected UUID userId(String email) {
        return jdbc.queryForObject("SELECT id FROM users WHERE email = ?", UUID.class, email);
    }

    /** Inserts a user that cannot sign in (seeding only). */
    protected UUID insertUser(String email, String displayName, String role, String status, Instant createdAt) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO users (id, email, display_name, password_hash, role, status, created_at, updated_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                id, email, displayName, UNUSABLE_HASH, role, status,
                Timestamp.from(createdAt), Timestamp.from(createdAt));
        return id;
    }

    protected UUID insertUser(String email, String role, String status) {
        return insertUser(email, email.substring(0, email.indexOf('@')), role, status, Instant.now());
    }

    protected UUID insertReview(UUID userId, long tmdbMovieId, int rating, String content, boolean hidden, Instant updatedAt) {
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO reviews (id, user_id, tmdb_movie_id, rating, content, created_at, updated_at, visibility, hidden_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                id, userId, tmdbMovieId, (short) rating, content,
                Timestamp.from(updatedAt), Timestamp.from(updatedAt),
                hidden ? "HIDDEN" : "VISIBLE", hidden ? Timestamp.from(updatedAt) : null);
        return id;
    }

    protected void insertWatchlistItem(UUID userId, long tmdbMovieId) {
        jdbc.update(
                "INSERT INTO watchlist_items (id, user_id, tmdb_movie_id, movie_title) VALUES (?, ?, ?, ?)",
                UUID.randomUUID(), userId, tmdbMovieId, "Seed title");
    }

    protected int auditCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM admin_audit_log", Integer.class);
    }
}
