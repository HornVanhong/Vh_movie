package com.moviewebsite.api.watchlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** FR-040 / FR-007–FR-009 amended: saving VH Movie catalogue entries (TC-119). */
class CatalogueWatchlistIT extends AdminIntegrationTestBase {

    @Test
    void savesPublishedEntriesAndShowsTheirCurrentDetails_TC119() throws Exception {
        Session user = userSession("saver@example.com");
        UUID entry = insertCatalogueMovie("Night Owl", "PUBLISHED", Instant.now(), LocalDate.of(2026, 5, 1));
        UUID poster = insertCatalogueImage(entry, "POSTER");
        UUID draft = insertCatalogueMovie("Secret", "DRAFT");

        add(user, "{\"catalogueMovieId\":\"" + entry + "\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.movieSource").value("CATALOGUE"))
                .andExpect(jsonPath("$.catalogueMovieId").value(entry.toString()))
                .andExpect(jsonPath("$.tmdbMovieId").doesNotExist())
                .andExpect(jsonPath("$.movieTitle").value("Night Owl"))
                .andExpect(jsonPath("$.releaseYear").value(2026))
                .andExpect(jsonPath("$.posterPath").doesNotExist())
                .andExpect(jsonPath("$.posterUrl").value("/api/v1/catalogue/images/" + poster));
        assertThat(jdbc.queryForMap(
                        "SELECT movie_title, poster_path, release_year FROM watchlist_items WHERE catalogue_movie_id = ?", entry))
                .allSatisfy((column, value) -> assertThat(value).as(column).isNull());

        add(user, "{\"catalogueMovieId\":\"" + entry + "\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WATCHLIST_ALREADY_EXISTS"));
        add(user, "{\"catalogueMovieId\":\"" + draft + "\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MOVIE_NOT_FOUND"));
        add(user, "{\"catalogueMovieId\":\"" + entry + "\",\"tmdbMovieId\":550}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        add(user, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mockMvc.perform(user.apply(get("/api/v1/users/me/watchlist/catalogue/" + entry + "/status")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movieSource").value("CATALOGUE"))
                .andExpect(jsonPath("$.inWatchlist").value(true));
        mockMvc.perform(user.apply(get("/api/v1/users/me/watchlist/catalogue/" + draft + "/status")))
                .andExpect(status().isNotFound());
        mockMvc.perform(user.apply(get("/api/v1/users/me/watchlist/catalogue/abc/status")))
                .andExpect(status().isNotFound());

        mockMvc.perform(user.apply(get("/api/v1/users/me/watchlist")))
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].movieTitle").value("Night Owl"));

        // The list always shows the entry's current title and poster.
        jdbc.update("UPDATE catalogue_movies SET title = 'Night Owl (Director''s Cut)' WHERE id = ?", entry);
        jdbc.update("DELETE FROM catalogue_movie_images WHERE id = ?", poster);
        UUID newPoster = insertCatalogueImage(entry, "POSTER");
        mockMvc.perform(user.apply(get("/api/v1/users/me/watchlist")))
                .andExpect(jsonPath("$.items[0].movieTitle").value("Night Owl (Director's Cut)"))
                .andExpect(jsonPath("$.items[0].posterUrl").value("/api/v1/catalogue/images/" + newPoster));

        mockMvc.perform(user.apply(delete("/api/v1/users/me/watchlist/catalogue/" + entry)))
                .andExpect(status().isNoContent());
        mockMvc.perform(user.apply(delete("/api/v1/users/me/watchlist/catalogue/" + entry)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("WATCHLIST_ITEM_NOT_FOUND"));
        mockMvc.perform(user.apply(get("/api/v1/users/me/watchlist")))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    private ResultActions add(Session user, String body) throws Exception {
        return mockMvc.perform(user.apply(post("/api/v1/users/me/watchlist"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }
}
