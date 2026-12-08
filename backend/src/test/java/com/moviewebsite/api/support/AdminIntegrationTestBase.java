package com.moviewebsite.api.support;

import com.moviewebsite.api.support.AuthTestClient.Session;
import com.jayway.jsonpath.JsonPath;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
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

    // ---- SPEC-007 catalogue helpers ----------------------------------------------------------

    /**
     * Seeds a catalogue entry directly. {@code PUBLISHED} and {@code ARCHIVED} entries get
     * {@code first_published_at}; {@code PUBLISHED} also gets {@code published_at = at}.
     */
    protected UUID insertCatalogueMovie(String title, String status, Instant at, LocalDate releaseDate) {
        UUID id = UUID.randomUUID();
        Timestamp ts = Timestamp.from(at);
        jdbc.update(
                "INSERT INTO catalogue_movies (id, title, release_date, status, first_published_at, published_at,"
                        + " created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                id, title, releaseDate == null ? null : Date.valueOf(releaseDate), status,
                "DRAFT".equals(status) ? null : ts, "PUBLISHED".equals(status) ? ts : null, ts, ts);
        return id;
    }

    protected UUID insertCatalogueMovie(String title, String status) {
        return insertCatalogueMovie(title, status, Instant.now(), null);
    }

    /** Seeds a stored (already sanitized) JPEG image of the given kind ({@code POSTER}/{@code BACKDROP}). */
    protected UUID insertCatalogueImage(UUID movieId, String kind) {
        UUID id = UUID.randomUUID();
        byte[] bytes = TestImages.jpeg(20, 30);
        jdbc.update(
                "INSERT INTO catalogue_movie_images (id, movie_id, kind, content_type, width, height, byte_size,"
                        + " rights_confirmed, credit) VALUES (?, ?, ?, 'image/jpeg', 20, 30, ?, TRUE, 'Seed credit')",
                id, movieId, kind, bytes.length);
        jdbc.update("INSERT INTO catalogue_image_data (image_id, bytes) VALUES (?, ?)", id, bytes);
        return id;
    }

    protected UUID insertCatalogueReview(UUID userId, UUID movieId, int rating, String content, boolean hidden) {
        UUID id = UUID.randomUUID();
        Timestamp now = Timestamp.from(Instant.now());
        jdbc.update(
                "INSERT INTO reviews (id, user_id, catalogue_movie_id, rating, content, created_at, updated_at,"
                        + " visibility, hidden_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                id, userId, movieId, (short) rating, content, now, now,
                hidden ? "HIDDEN" : "VISIBLE", hidden ? now : null);
        return id;
    }

    /** Creates a draft through the admin API and returns its ID. */
    protected UUID createMovie(Session admin, String title) throws Exception {
        MvcResult res = mockMvc.perform(admin.apply(MockMvcRequestBuilders.post("/api/v1/admin/movies"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"%s\"}".formatted(title)))
                .andReturn();
        if (res.getResponse().getStatus() != 201) {
            throw new AssertionError("create failed: " + res.getResponse().getContentAsString());
        }
        return UUID.fromString(JsonPath.read(res.getResponse().getContentAsString(), "$.id"));
    }

    protected long movieVersion(UUID movieId) {
        return jdbc.queryForObject("SELECT version FROM catalogue_movies WHERE id = ?", Long.class, movieId);
    }

    /** Multipart {@code PUT /admin/movies/{id}/images/{kind}}; null {@code rightsConfirmed}/{@code credit} are omitted. */
    protected MockMultipartHttpServletRequestBuilder imageUpload(
            UUID movieId, String kind, byte[] bytes, String contentType, String rightsConfirmed, String credit) {
        MockMultipartHttpServletRequestBuilder builder = MockMvcRequestBuilders.multipart(
                HttpMethod.PUT, "/api/v1/admin/movies/" + movieId + "/images/" + kind);
        builder.file(new MockMultipartFile("file", "upload.bin", contentType, bytes));
        if (rightsConfirmed != null) {
            builder.param("rightsConfirmed", rightsConfirmed);
        }
        if (credit != null) {
            builder.param("credit", credit);
        }
        return builder;
    }

    protected ResultActions uploadPoster(Session admin, UUID movieId, byte[] jpeg) throws Exception {
        return mockMvc.perform(admin.apply(imageUpload(movieId, "poster", jpeg, "image/jpeg", "true", null)));
    }

    protected int auditCount(String action) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM admin_audit_log WHERE action = ?", Integer.class, action);
    }

    protected int auditCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM admin_audit_log", Integer.class);
    }
}
