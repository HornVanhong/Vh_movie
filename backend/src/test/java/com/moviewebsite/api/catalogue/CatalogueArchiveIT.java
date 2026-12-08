package com.moviewebsite.api.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** FR-042 / FR-008, FR-011, FR-013, FR-022 amended: archiving hides, republishing restores (TC-121). */
class CatalogueArchiveIT extends AdminIntegrationTestBase {

    @Test
    void archiveHidesSavedItemsAndReviewsWithoutDeletingThem_TC121() throws Exception {
        Session user = userSession("fan@example.com");
        Session admin = adminSession("archiver@example.com");
        UUID entry = insertCatalogueMovie("Night Owl", "PUBLISHED");
        insertCatalogueImage(entry, "POSTER");
        insertWatchlistItem(userId("fan@example.com"), 550L);
        mockMvc.perform(user.apply(post("/api/v1/users/me/watchlist"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"catalogueMovieId\":\"" + entry + "\"}"))
                .andExpect(status().isCreated());
        UUID review = insertCatalogueReview(userId("fan@example.com"), entry, 5, "Loved it", false);
        Map<String, Object> reviewBefore = jdbc.queryForMap("SELECT * FROM reviews WHERE id = ?", review);
        mockMvc.perform(user.apply(get("/api/v1/users/me/watchlist"))).andExpect(jsonPath("$.totalItems").value(2));

        setStatus(admin, entry, "ARCHIVED", 0);

        mockMvc.perform(user.apply(get("/api/v1/users/me/watchlist")))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].movieSource").value("TMDB"));
        mockMvc.perform(get("/api/v1/catalogue/movies/" + entry + "/reviews")).andExpect(status().isNotFound());
        mockMvc.perform(user.apply(post("/api/v1/users/me/watchlist"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"catalogueMovieId\":\"" + entry + "\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(user.apply(patch("/api/v1/reviews/" + review))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"));
        mockMvc.perform(user.apply(delete("/api/v1/reviews/" + review)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"));
        mockMvc.perform(user.apply(delete("/api/v1/users/me/watchlist/catalogue/" + entry)))
                .andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM watchlist_items WHERE catalogue_movie_id = ?", Integer.class, entry)).isEqualTo(1);
        assertThat(jdbc.queryForMap("SELECT * FROM reviews WHERE id = ?", review)).isEqualTo(reviewBefore);

        // Another user still gets 403 (ownership is checked first), not a hint about the entry.
        Session stranger = userSession("stranger@example.com");
        mockMvc.perform(stranger.apply(delete("/api/v1/reviews/" + review))).andExpect(status().isForbidden());

        mockMvc.perform(admin.apply(get("/api/v1/admin/reviews").param("catalogueMovieId", entry.toString())))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].catalogueMovieStatus").value("ARCHIVED"));

        setStatus(admin, entry, "PUBLISHED", 1);

        mockMvc.perform(user.apply(get("/api/v1/users/me/watchlist"))).andExpect(jsonPath("$.totalItems").value(2));
        mockMvc.perform(get("/api/v1/catalogue/movies/" + entry + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewCount").value(1))
                .andExpect(jsonPath("$.reviews.items[0].content").value("Loved it"));
        assertThat(jdbc.queryForMap("SELECT * FROM reviews WHERE id = ?", review)).isEqualTo(reviewBefore);
    }

    private void setStatus(Session admin, UUID entry, String status, long version) throws Exception {
        mockMvc.perform(admin.apply(patch("/api/v1/admin/movies/" + entry + "/status"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"%s\",\"reason\":\"Test\",\"version\":%d}".formatted(status, version)))
                .andExpect(status().isOk());
    }
}
