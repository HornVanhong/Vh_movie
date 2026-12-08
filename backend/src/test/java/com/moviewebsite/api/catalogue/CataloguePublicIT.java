package com.moviewebsite.api.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.moviewebsite.api.support.AdminIntegrationTestBase;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** FR-037–FR-039 public detail, homepage list and search block (TC-117, TC-118). */
class CataloguePublicIT extends AdminIntegrationTestBase {

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void onlyPublishedEntriesAreVisibleAndOthersLookIdentical_TC117() throws Exception {
        UUID published = insertCatalogueMovie("Night Owl", "PUBLISHED", Instant.now(), LocalDate.of(2026, 5, 1));
        jdbc.update("UPDATE catalogue_movies SET overview = '<b>bold</b>', trailer_youtube_key = 'dQw4w9WgXcQ',"
                + " runtime_minutes = 104 WHERE id = ?", published);
        jdbc.update("INSERT INTO catalogue_movie_genres (movie_id, genre) VALUES (?, 'THRILLER'), (?, 'DRAMA')",
                published, published);
        UUID poster = insertCatalogueImage(published, "POSTER");

        String body = mockMvc.perform(get("/api/v1/catalogue/movies/" + published))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Night Owl"))
                .andExpect(jsonPath("$.overview").value("<b>bold</b>"))
                .andExpect(jsonPath("$.genres[0]").value("DRAMA"))
                .andExpect(jsonPath("$.posterUrl").value("/api/v1/catalogue/images/" + poster))
                .andExpect(jsonPath("$.posterCredit").value("Seed credit"))
                .andExpect(jsonPath("$.trailerYoutubeKey").value("dQw4w9WgXcQ"))
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(body);
        for (String hidden : new String[] {"status", "version", "createdAt", "updatedAt", "firstPublishedAt",
                "createdByUserId", "updatedByUserId", "poster", "byteSize", "width"}) {
            assertThat(json.has(hidden)).as(hidden).isFalse();
        }

        UUID draft = insertCatalogueMovie("Secret", "DRAFT");
        UUID archived = insertCatalogueMovie("Gone", "ARCHIVED");
        String expected = null;
        for (String id : new String[] {draft.toString(), archived.toString(), UUID.randomUUID().toString(), "abc"}) {
            String notFound = mockMvc.perform(get("/api/v1/catalogue/movies/" + id))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("MOVIE_NOT_FOUND"))
                    .andReturn().getResponse().getContentAsString();
            ObjectNode normalized = (ObjectNode) objectMapper.readTree(notFound);
            normalized.remove("path");
            normalized.remove("timestamp");
            assertThat(notFound).doesNotContain(id.equals("abc") ? "\"message\":\"abc" : id.substring(0, 8) + "\",");
            if (expected == null) {
                expected = normalized.toString();
            }
            assertThat(normalized.toString()).isEqualTo(expected);
        }
    }

    @Test
    void homepageListAndSearchBlock_TC118() throws Exception {
        Instant base = Instant.parse("2026-01-01T00:00:00Z");
        for (int i = 1; i <= 21; i++) {
            insertCatalogueMovie("Movie " + i, "PUBLISHED", base.plusSeconds(i * 60L), LocalDate.of(2025, 1, 1));
        }
        insertCatalogueMovie("Night Owl", "PUBLISHED", base.plusSeconds(10_000), LocalDate.of(2026, 3, 1));
        insertCatalogueMovie("Night Undated", "PUBLISHED", base.plusSeconds(9_000), null);
        insertCatalogueMovie("Night Draft", "DRAFT");
        insertCatalogueMovie("Night Archived", "ARCHIVED");
        insertCatalogueMovie("100% Night", "PUBLISHED", base.plusSeconds(5), LocalDate.of(2020, 1, 1));

        mockMvc.perform(get("/api/v1/catalogue/movies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.results.length()").value(20))
                .andExpect(jsonPath("$.results[0].title").value("Night Owl"))
                .andExpect(jsonPath("$.results[1].title").value("Night Undated"))
                .andExpect(jsonPath("$.results[2].title").value("Movie 21"))
                .andExpect(jsonPath("$.results[*].title", Matchers.not(Matchers.hasItem("Night Draft"))));
        mockMvc.perform(get("/api/v1/catalogue/movies").param("limit", "21"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/catalogue/movies").param("limit", "0")).andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/v1/catalogue/movies").param("query", "night"))
                .andExpect(jsonPath("$.results.length()").value(3))
                .andExpect(jsonPath("$.results[*].title",
                        Matchers.containsInAnyOrder("Night Owl", "Night Undated", "100% Night")));
        mockMvc.perform(get("/api/v1/catalogue/movies").param("query", "NIGHT").param("year", "2026"))
                .andExpect(jsonPath("$.results.length()").value(1))
                .andExpect(jsonPath("$.results[0].title").value("Night Owl"));
        mockMvc.perform(get("/api/v1/catalogue/movies").param("query", "%"))
                .andExpect(jsonPath("$.results.length()").value(1))
                .andExpect(jsonPath("$.results[0].title").value("100% Night"));
        mockMvc.perform(get("/api/v1/catalogue/movies").param("query", "night").param("limit", "1"))
                .andExpect(jsonPath("$.results.length()").value(1));

        mockMvc.perform(get("/api/v1/catalogue/movies").param("year", "2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mockMvc.perform(get("/api/v1/catalogue/movies").param("query", "  "))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/catalogue/movies").param("query", "q".repeat(101)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/catalogue/movies").param("query", "night").param("year", "1800"))
                .andExpect(status().isBadRequest());
    }
}
