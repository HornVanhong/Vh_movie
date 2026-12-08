package com.moviewebsite.api.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** FR-030–FR-032, FR-034 admin create/list/edit (TC-105–TC-109, TC-114 API part). */
class AdminMovieCrudIT extends AdminIntegrationTestBase {

    private Session admin;

    @BeforeEach
    void signIn() throws Exception {
        admin = adminSession("catalogue.admin@example.com");
    }

    @Test
    void createsDraftWithOneAuditEntryAndStaysPrivate_TC105() throws Exception {
        String id = com.jayway.jsonpath.JsonPath.read(postJson("""
                {"title":"  Night Owl  ","overview":"<script>x</script>","releaseDate":"2026-05-01",
                 "runtimeMinutes":104,"genres":["THRILLER","DRAMA"],"reason":"New indie"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Night Owl"))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.genres[0]").value("DRAMA"))
                .andExpect(jsonPath("$.overview").value("<script>x</script>"))
                .andExpect(jsonPath("$.poster").doesNotExist())
                .andReturn().getResponse().getContentAsString(), "$.id");

        Map<String, Object> entry = jdbc.queryForMap("SELECT * FROM admin_audit_log");
        assertThat(entry.get("action")).isEqualTo("MOVIE_CREATED");
        assertThat(entry.get("target_type")).isEqualTo("MOVIE");
        assertThat(entry.get("target_id").toString()).isEqualTo(id);
        assertThat(entry.get("before_state")).isNull();
        assertThat(entry.get("after_state")).isEqualTo("DRAFT");
        assertThat(entry.get("reason")).isEqualTo("New indie");

        postJson("{\"title\":\"No reason\"}").andExpect(status().isCreated());
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM admin_audit_log WHERE action = 'MOVIE_CREATED' AND reason IS NULL", Integer.class))
                .isEqualTo(1);

        mockMvc.perform(get("/api/v1/catalogue/movies/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MOVIE_NOT_FOUND"));
    }

    @Test
    void invalidCreatesSaveNothing_TC106() throws Exception {
        String[] bodies = {
            "{\"title\":\"   \"}",
            "{\"title\":\"" + "a".repeat(301) + "\"}",
            "{\"title\":\"T\",\"runtimeMinutes\":0}",
            "{\"title\":\"T\",\"runtimeMinutes\":1000}",
            "{\"title\":\"T\",\"genres\":[\"ACTION\",\"DRAMA\",\"COMEDY\",\"HORROR\",\"WAR\",\"MUSIC\"]}",
            "{\"title\":\"T\",\"genres\":[\"ACTION\",\"ACTION\"]}",
            "{\"title\":\"T\",\"overview\":\"" + "o".repeat(2001) + "\"}",
            "{\"title\":\"T\",\"reason\":\"" + "r".repeat(501) + "\"}"
        };
        for (String body : bodies) {
            postJson(body).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
        postJson("{\"title\":\"T\",\"genres\":[\"SPACE_OPERA\"]}").andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM catalogue_movies", Integer.class)).isZero();
        assertThat(auditCount()).isZero();
    }

    @Test
    void listsWithLiteralSearchStatusFilterAndBounds_TC107() throws Exception {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        insertCatalogueMovie("Night Shift", "DRAFT", now.minusSeconds(30), null);
        insertCatalogueMovie("Night Owl", "PUBLISHED", now.minusSeconds(10), null);
        insertCatalogueMovie("Day One", "ARCHIVED", now.minusSeconds(20), null);
        insertCatalogueMovie("100% Real", "DRAFT", now.minusSeconds(40), null);

        mockMvc.perform(admin.apply(get("/api/v1/admin/movies").param("q", "night")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items[0].title").value("Night Owl"))
                .andExpect(jsonPath("$.items[1].title").value("Night Shift"))
                .andExpect(jsonPath("$.items[0].hasPoster").value(false));
        mockMvc.perform(admin.apply(get("/api/v1/admin/movies").param("status", "ARCHIVED")))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Day One"));
        mockMvc.perform(admin.apply(get("/api/v1/admin/movies").param("q", "%")))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].title").value("100% Real"));
        mockMvc.perform(admin.apply(get("/api/v1/admin/movies")))
                .andExpect(jsonPath("$.items[0].title").value("Night Owl"))
                .andExpect(jsonPath("$.items[3].title").value("100% Real"));
        mockMvc.perform(admin.apply(get("/api/v1/admin/movies").param("size", "51")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(admin.apply(get("/api/v1/admin/movies").param("q", "q".repeat(101))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void editRecordsChangedFieldNamesAndNoOpWritesNothing_TC108() throws Exception {
        UUID id = createMovie(admin, "Original");
        String body = "{\"title\":\"Renamed\",\"runtimeMinutes\":95,\"version\":0,\"reason\":\"Typo\"}";
        putJson(id, body)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Renamed"))
                .andExpect(jsonPath("$.runtimeMinutes").value(95))
                .andExpect(jsonPath("$.version").value(1));

        Map<String, Object> entry = jdbc.queryForMap("SELECT * FROM admin_audit_log WHERE action = 'MOVIE_UPDATED'");
        assertThat(entry.get("changed_fields")).isEqualTo("title,runtimeMinutes");
        assertThat(entry.get("before_state")).isEqualTo("DRAFT");
        assertThat(entry.get("after_state")).isEqualTo("DRAFT");
        assertThat(entry.get("reason")).isEqualTo("Typo");
        assertNoAuditColumnContains("Renamed", "Original", "95");

        putJson(id, body.replace("\"version\":0", "\"version\":1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));
        assertThat(auditCount("MOVIE_UPDATED")).isEqualTo(1);
        assertThat(movieVersion(id)).isEqualTo(1);
    }

    @Test
    void staleVersionUnknownMalformedAndInvalidEditsAreRejected_TC109() throws Exception {
        UUID id = createMovie(admin, "Shared");
        Session other = adminSession("second.admin@example.com");
        mockMvc.perform(other.apply(put("/api/v1/admin/movies/" + id))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"B wins\",\"version\":0}"))
                .andExpect(status().isOk());
        int before = auditCount();

        putJson(id, "{\"title\":\"A loses\",\"version\":0}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MOVIE_VERSION_CONFLICT"));
        assertThat(jdbc.queryForObject("SELECT title FROM catalogue_movies WHERE id = ?", String.class, id))
                .isEqualTo("B wins");

        putJson(UUID.randomUUID(), "{\"title\":\"X\",\"version\":0}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MOVIE_NOT_FOUND"));
        mockMvc.perform(admin.apply(put("/api/v1/admin/movies/abc"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"X\",\"version\":0}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MOVIE_NOT_FOUND"));
        mockMvc.perform(admin.apply(get("/api/v1/admin/movies/abc")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MOVIE_NOT_FOUND"));
        putJson(id, "{\"title\":\"\",\"version\":1}").andExpect(status().isBadRequest());
        putJson(id, "{\"title\":\"No version\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(auditCount()).isEqualTo(before);
    }

    @Test
    void trailerLinkIsStoredAsKeyAndCanBeCleared_TC114() throws Exception {
        UUID id = createMovie(admin, "Trailer test");
        putJson(id, "{\"title\":\"Trailer test\",\"trailerUrl\":\"https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=10\",\"version\":0}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trailerYoutubeKey").value("dQw4w9WgXcQ"));
        assertThat(jdbc.queryForObject("SELECT trailer_youtube_key FROM catalogue_movies WHERE id = ?", String.class, id))
                .isEqualTo("dQw4w9WgXcQ");
        assertThat(jdbc.queryForObject(
                "SELECT changed_fields FROM admin_audit_log WHERE action = 'MOVIE_UPDATED'", String.class))
                .isEqualTo("trailer");

        for (String bad : new String[] {
            "https://youtube.com.evil.example/watch?v=dQw4w9WgXcQ", "javascript:alert(1)", "http://youtu.be/dQw4w9WgXcQ"}) {
            putJson(id, "{\"title\":\"Trailer test\",\"trailerUrl\":\"" + bad + "\",\"version\":1}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("trailerUrl"));
        }
        assertThat(movieVersion(id)).isEqualTo(1);

        putJson(id, "{\"title\":\"Trailer test\",\"trailerUrl\":\"\",\"version\":1}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trailerYoutubeKey").doesNotExist());
        assertThat(auditCount("MOVIE_UPDATED")).isEqualTo(2);
    }

    private ResultActions postJson(String body) throws Exception {
        return mockMvc.perform(admin.apply(post("/api/v1/admin/movies"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions putJson(UUID id, String body) throws Exception {
        return mockMvc.perform(admin.apply(put("/api/v1/admin/movies/" + id))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void assertNoAuditColumnContains(String... values) {
        for (Map<String, Object> row : jdbc.queryForList(
                "SELECT before_state, after_state, reason, changed_fields FROM admin_audit_log")) {
            for (Object column : row.values()) {
                for (String value : values) {
                    if (column != null) {
                        assertThat(column.toString()).doesNotContain(value);
                    }
                }
            }
        }
    }
}
