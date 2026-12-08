package com.moviewebsite.api.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import com.moviewebsite.api.support.TestImages;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** FR-035 publish/archive/restore and FR-036 delete (TC-115, TC-116). */
class AdminMovieStatusIT extends AdminIntegrationTestBase {

    private Session admin;

    @BeforeEach
    void signIn() throws Exception {
        admin = adminSession("status.admin@example.com");
    }

    @Test
    void lifecycleTransitionsAndAudit_TC115() throws Exception {
        UUID id = createMovie(admin, "Lifecycle");
        setStatus(id, "PUBLISHED", "Ready", 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MOVIE_POSTER_REQUIRED"));
        uploadPoster(admin, id, TestImages.jpeg(40, 60)).andExpect(status().isOk()); // version 1

        setStatus(id, "ARCHIVED", "Skip", 1)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MOVIE_STATUS_TRANSITION_NOT_ALLOWED"));
        setStatus(id, "PUBLISHED", "   ", 1)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        setStatus(id, "PUBLISHED", "Ready", 0)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MOVIE_VERSION_CONFLICT"));

        setStatus(id, "PUBLISHED", "Ready", 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"))
                .andExpect(jsonPath("$.firstPublishedAt").exists())
                .andExpect(jsonPath("$.version").value(2));
        mockMvc.perform(get("/api/v1/catalogue/movies/" + id)).andExpect(status().isOk());
        setStatus(id, "PUBLISHED", "Again", 2)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MOVIE_STATUS_UNCHANGED"));

        setStatus(id, "ARCHIVED", "Rights expired", 2).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/catalogue/movies/" + id)).andExpect(status().isNotFound());
        setStatus(id, "DRAFT", "Back", 3)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MOVIE_STATUS_TRANSITION_NOT_ALLOWED"));

        setStatus(id, "PUBLISHED", "Renewed", 3).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/catalogue/movies/" + id)).andExpect(status().isOk());

        assertEntry("MOVIE_PUBLISHED", "DRAFT", "PUBLISHED", "Ready");
        assertEntry("MOVIE_ARCHIVED", "PUBLISHED", "ARCHIVED", "Rights expired");
        assertEntry("MOVIE_RESTORED", "ARCHIVED", "PUBLISHED", "Renewed");
        assertThat(auditCount()).isEqualTo(5); // created, poster, published, archived, restored
    }

    @Test
    void onlyNeverPublishedDraftsCanBeDeleted_TC116() throws Exception {
        UUID draft = createMovie(admin, "Disposable");
        jdbc.update("INSERT INTO catalogue_movie_genres (movie_id, genre) VALUES (?, 'DRAMA')", draft);
        insertCatalogueImage(draft, "POSTER");
        insertCatalogueImage(draft, "BACKDROP");

        deleteMovie(draft, "{\"reason\":\"  \"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        deleteMovie(draft, "{\"reason\":\"Duplicate draft\"}").andExpect(status().isNoContent());
        for (String table : new String[] {"catalogue_movies", "catalogue_movie_genres", "catalogue_movie_images", "catalogue_image_data"}) {
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class)).as(table).isZero();
        }
        assertEntry("MOVIE_DELETED", "DRAFT", null, "Duplicate draft");

        UUID published = insertCatalogueMovie("Live", "PUBLISHED");
        UUID archived = insertCatalogueMovie("Old", "ARCHIVED");
        for (UUID id : new UUID[] {published, archived}) {
            deleteMovie(id, "{\"reason\":\"Remove\"}")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("MOVIE_NOT_DELETABLE"));
        }
        deleteMovie(UUID.randomUUID(), "{\"reason\":\"Remove\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MOVIE_NOT_FOUND"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM catalogue_movies", Integer.class)).isEqualTo(2);
        assertThat(auditCount("MOVIE_DELETED")).isEqualTo(1);
    }

    private ResultActions setStatus(UUID id, String status, String reason, long version) throws Exception {
        return mockMvc.perform(admin.apply(patch("/api/v1/admin/movies/" + id + "/status"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"%s\",\"reason\":\"%s\",\"version\":%d}".formatted(status, reason, version)));
    }

    private ResultActions deleteMovie(UUID id, String body) throws Exception {
        return mockMvc.perform(admin.apply(delete("/api/v1/admin/movies/" + id))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void assertEntry(String action, String before, String after, String reason) {
        Map<String, Object> row = jdbc.queryForMap("SELECT * FROM admin_audit_log WHERE action = ?", action);
        assertThat(row.get("target_type")).isEqualTo("MOVIE");
        assertThat(row.get("before_state")).isEqualTo(before);
        assertThat(row.get("after_state")).isEqualTo(after);
        assertThat(row.get("reason")).isEqualTo(reason);
    }
}
