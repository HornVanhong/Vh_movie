package com.moviewebsite.api.review;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** FR-041 / FR-010, FR-013, FR-025, FR-026 amended: reviews of catalogue entries (TC-120). */
class CatalogueReviewIT extends AdminIntegrationTestBase {

    @Test
    void reviewsFollowTheTmdbRulesIncludingModeration_TC120() throws Exception {
        Session author = userSession("critic@example.com");
        Session admin = adminSession("mod.c@example.com");
        UUID entry = insertCatalogueMovie("Night Owl", "PUBLISHED");
        UUID draft = insertCatalogueMovie("Secret", "DRAFT");
        String path = "/api/v1/catalogue/movies/" + entry + "/reviews";

        String created = review(author, path, "{\"rating\":4,\"content\":\"  Tense and quiet  \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.movieSource").value("CATALOGUE"))
                .andExpect(jsonPath("$.catalogueMovieId").value(entry.toString()))
                .andExpect(jsonPath("$.tmdbMovieId").doesNotExist())
                .andExpect(jsonPath("$.content").value("Tense and quiet"))
                .andExpect(jsonPath("$.isOwner").value(true))
                .andReturn().getResponse().getContentAsString();
        String reviewId = JsonPath.read(created, "$.id");

        mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(4.0))
                .andExpect(jsonPath("$.reviewCount").value(1))
                .andExpect(jsonPath("$.reviews.items[0].authorDisplayName").value("User critic"))
                .andExpect(jsonPath("$.reviews.items[0].isOwner").value(false));

        mockMvc.perform(admin.apply(patch("/api/v1/admin/reviews/" + reviewId + "/visibility"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibility\":\"HIDDEN\",\"reason\":\"Spoilers\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(get(path))
                .andExpect(jsonPath("$.reviewCount").value(0))
                .andExpect(jsonPath("$.reviews.items.length()").value(0));
        mockMvc.perform(author.apply(get(path)))
                .andExpect(jsonPath("$.reviews.items[0].id").value(reviewId))
                .andExpect(jsonPath("$.reviews.items[0].hiddenByModerator").value(true));

        review(author, path, "{\"rating\":2}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVIEW_ALREADY_EXISTS"));
        review(author, "/api/v1/catalogue/movies/" + draft + "/reviews", "{\"rating\":3}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MOVIE_NOT_FOUND"));
        mockMvc.perform(get("/api/v1/catalogue/movies/" + draft + "/reviews")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/catalogue/movies/abc/reviews")).andExpect(status().isNotFound());
        review(author, path, "{\"rating\":6}").andExpect(status().isBadRequest());
        mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":3}"))
                .andExpect(status().isForbidden()); // anonymous write without CSRF (LESSONS_LEARNED)
    }

    private ResultActions review(Session user, String path, String body) throws Exception {
        return mockMvc.perform(user.apply(post(path)).contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
