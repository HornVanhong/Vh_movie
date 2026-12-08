package com.moviewebsite.api.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** FR-022 / FR-023 / FR-024 / FR-027: moderation list, hide and restore (TC-081–TC-083). */
class ReviewModerationIT extends AdminIntegrationTestBase {

    @Autowired
    private ObjectMapper objectMapper;

    private Session admin;
    private UUID adminId;
    private UUID ann;
    private UUID bob;
    private final Instant base = Instant.parse("2026-12-01T10:00:00Z");

    @BeforeEach
    void seed() throws Exception {
        admin = adminSession("moderator@example.com");
        adminId = userId("moderator@example.com");
        ann = insertUser("ann.m@example.com", "USER", "ACTIVE");
        bob = insertUser("bob.m@example.com", "USER", "ACTIVE");
    }

    @Test
    void listFiltersOrderAndPrivacy_TC081() throws Exception {
        UUID oldest = insertReview(ann, 550L, 5, "Great", false, base);
        UUID middle = insertReview(bob, 13L, 4, "Fine", false, base.plusSeconds(60));
        UUID newest = insertReview(bob, 550L, 1, "Rude", true, base.plusSeconds(120));

        list(Map.of()).andExpect(jsonPath("$.items[*].id", contains(newest.toString(), middle.toString(), oldest.toString())));
        list(Map.of("visibility", "HIDDEN"))
                .andExpect(jsonPath("$.items[*].id", contains(newest.toString())))
                .andExpect(jsonPath("$.items[0].hiddenAt").isNotEmpty());
        list(Map.of("tmdbMovieId", "550")).andExpect(jsonPath("$.items[*].id", contains(newest.toString(), oldest.toString())));
        list(Map.of("authorId", ann.toString()))
                .andExpect(jsonPath("$.items[*].id", contains(oldest.toString())))
                .andExpect(jsonPath("$.items[0].authorDisplayName").value("ann.m"))
                .andExpect(jsonPath("$.items[0].authorId").value(ann.toString()));

        String body = list(Map.of()).andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("@").doesNotContain("title");

        list(Map.of("visibility", "GONE")).andExpect(status().isBadRequest());
        list(Map.of("tmdbMovieId", "0")).andExpect(status().isBadRequest());
        list(Map.of("authorId", "xyz")).andExpect(status().isBadRequest());
        list(Map.of("size", "0")).andExpect(status().isBadRequest());
    }

    @Test
    void hideKeepsContentAndWritesOneEntry_TC082() throws Exception {
        UUID review = insertReview(ann, 550L, 1, "Offensive words", false, base);

        change(review, "HIDDEN", "Abusive language")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visibility").value("HIDDEN"))
                .andExpect(jsonPath("$.hiddenAt").isNotEmpty())
                .andExpect(jsonPath("$.content").value("Offensive words"))
                .andExpect(jsonPath("$.rating").value(1));

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT content, rating, updated_at, hidden_by_user_id FROM reviews WHERE id = ?", review);
        assertThat(row.get("content")).isEqualTo("Offensive words");
        assertThat(((java.sql.Timestamp) row.get("updated_at")).toInstant().truncatedTo(ChronoUnit.MILLIS))
                .isEqualTo(base.truncatedTo(ChronoUnit.MILLIS));
        assertThat(row.get("hidden_by_user_id")).isEqualTo(adminId);
        Map<String, Object> entry = jdbc.queryForMap("SELECT * FROM admin_audit_log");
        assertThat(entry.get("action")).isEqualTo("REVIEW_HIDDEN");
        assertThat(entry.get("target_type")).isEqualTo("REVIEW");
        assertThat(entry.get("target_id")).isEqualTo(review);
        assertThat(entry.get("actor_id")).isEqualTo(adminId);
        assertThat(entry.get("reason")).isEqualTo("Abusive language");
        assertThat(entry.get("before_state")).isEqualTo("VISIBLE");
        assertThat(entry.get("after_state")).isEqualTo("HIDDEN");

        change(review, "HIDDEN", "Again").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VISIBILITY_UNCHANGED"));
        change(review, "VISIBLE", "   ").andExpect(status().isBadRequest());
        change(UUID.randomUUID(), "HIDDEN", "Ghost").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"));
        assertThat(auditCount()).isEqualTo(1);
    }

    @Test
    void restoreReturnsReviewToPublicViewAndWritesEntry_TC083() throws Exception {
        UUID review = insertReview(ann, 550L, 3, "Borderline", true, base);
        mockMvc.perform(get("/api/v1/movies/550/reviews")).andExpect(jsonPath("$.reviewCount").value(0));

        change(review, "VISIBLE", "Context checked")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.visibility").value("VISIBLE"))
                .andExpect(jsonPath("$.hiddenAt").doesNotExist());
        assertThat(jdbc.queryForObject("SELECT action FROM admin_audit_log", String.class)).isEqualTo("REVIEW_RESTORED");

        mockMvc.perform(get("/api/v1/movies/550/reviews"))
                .andExpect(jsonPath("$.reviewCount").value(1))
                .andExpect(jsonPath("$.averageRating").value(3.0))
                .andExpect(jsonPath("$.reviews.items[0].content").value("Borderline"));

        change(review, "VISIBLE", "Again").andExpect(status().isConflict());
        assertThat(auditCount()).isEqualTo(1);
    }

    private ResultActions list(Map<String, String> params) throws Exception {
        var request = get("/api/v1/admin/reviews");
        params.forEach(request::param);
        return mockMvc.perform(admin.apply(request));
    }

    private ResultActions change(UUID reviewId, String visibility, String reason) throws Exception {
        return mockMvc.perform(admin.apply(patch("/api/v1/admin/reviews/" + reviewId + "/visibility"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("visibility", visibility, "reason", reason))));
    }

    @Test
    void catalogueFilterAndFields_TC125() throws Exception {
        UUID entry = insertCatalogueMovie("Night Owl", "ARCHIVED");
        UUID other = insertCatalogueMovie("Day One", "PUBLISHED");
        UUID onEntry = insertCatalogueReview(ann, entry, 4, "Catalogue review", false);
        insertCatalogueReview(bob, other, 2, "Other entry", false);
        insertReview(bob, 550L, 3, "TMDB review", false, base);

        mockMvc.perform(admin.apply(get("/api/v1/admin/reviews").param("catalogueMovieId", entry.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(onEntry.toString()))
                .andExpect(jsonPath("$.items[0].movieSource").value("CATALOGUE"))
                .andExpect(jsonPath("$.items[0].catalogueMovieId").value(entry.toString()))
                .andExpect(jsonPath("$.items[0].catalogueMovieTitle").value("Night Owl"))
                .andExpect(jsonPath("$.items[0].catalogueMovieStatus").value("ARCHIVED"))
                .andExpect(jsonPath("$.items[0].tmdbMovieId").doesNotExist());

        mockMvc.perform(admin.apply(get("/api/v1/admin/reviews").param("tmdbMovieId", "550")))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].movieSource").value("TMDB"))
                .andExpect(jsonPath("$.items[0].tmdbMovieId").value(550))
                .andExpect(jsonPath("$.items[0].catalogueMovieId").doesNotExist())
                .andExpect(jsonPath("$.items[0].catalogueMovieTitle").doesNotExist());

        mockMvc.perform(admin.apply(get("/api/v1/admin/reviews")
                        .param("tmdbMovieId", "550").param("catalogueMovieId", entry.toString())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // Hide works on a review of an archived entry (OQ-FRD-031) and keeps the catalogue fields.
        mockMvc.perform(admin.apply(patch("/api/v1/admin/reviews/" + onEntry + "/visibility"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibility\":\"HIDDEN\",\"reason\":\"Spoilers\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.catalogueMovieTitle").value("Night Owl"))
                .andExpect(jsonPath("$.visibility").value("HIDDEN"));
    }
}
