package com.moviewebsite.api.admin;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** FR-018: exact dashboard counts from application-owned data (TC-072). */
class AdminDashboardIT extends AdminIntegrationTestBase {

    @Test
    void countsMatchSeededDataThenDropToTheAdminOnly_TC072() throws Exception {
        Session admin = adminSession("counter@example.com");
        UUID ann = insertUser("ann@example.com", "USER", "ACTIVE");
        UUID bob = insertUser("bob@example.com", "USER", "ACTIVE");
        UUID sue = insertUser("sue@example.com", "USER", "SUSPENDED");
        Instant now = Instant.now();
        insertReview(ann, 550L, 5, "a", false, now);
        insertReview(ann, 13L, 4, "b", false, now);
        insertReview(bob, 550L, 3, "c", false, now);
        insertReview(sue, 550L, 1, "d", true, now);
        for (long movie = 1; movie <= 3; movie++) insertWatchlistItem(ann, movie);
        for (long movie = 1; movie <= 2; movie++) insertWatchlistItem(bob, movie);

        mockMvc.perform(admin.apply(get("/api/v1/admin/dashboard/summary")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(4))
                .andExpect(jsonPath("$.activeUsers").value(3))
                .andExpect(jsonPath("$.suspendedUsers").value(1))
                .andExpect(jsonPath("$.adminUsers").value(1))
                .andExpect(jsonPath("$.totalReviews").value(4))
                .andExpect(jsonPath("$.visibleReviews").value(3))
                .andExpect(jsonPath("$.hiddenReviews").value(1))
                .andExpect(jsonPath("$.watchlistItems").value(5))
                .andExpect(jsonPath("$.usersWithWatchlistItems").value(2))
                .andExpect(jsonPath("$.generatedAt").isNotEmpty());

        jdbc.update("DELETE FROM users WHERE email <> 'counter@example.com'");

        mockMvc.perform(admin.apply(get("/api/v1/admin/dashboard/summary")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(1))
                .andExpect(jsonPath("$.adminUsers").value(1))
                .andExpect(jsonPath("$.totalReviews").value(0))
                .andExpect(jsonPath("$.visibleReviews").value(0))
                .andExpect(jsonPath("$.hiddenReviews").value(0))
                .andExpect(jsonPath("$.watchlistItems").value(0))
                .andExpect(jsonPath("$.usersWithWatchlistItems").value(0));
    }

    @Test
    void catalogueCountsByStatus_TC123() throws Exception {
        Session admin = adminSession("movie.counter@example.com");
        mockMvc.perform(admin.apply(get("/api/v1/admin/dashboard/summary")))
                .andExpect(jsonPath("$.publishedMovies").value(0))
                .andExpect(jsonPath("$.draftMovies").value(0))
                .andExpect(jsonPath("$.archivedMovies").value(0));

        UUID ann = insertUser("ann.c@example.com", "USER", "ACTIVE");
        insertReview(ann, 550L, 5, "a", false, Instant.now());
        insertWatchlistItem(ann, 550L);
        insertCatalogueMovie("P1", "PUBLISHED");
        insertCatalogueMovie("P2", "PUBLISHED");
        insertCatalogueMovie("D1", "DRAFT");
        insertCatalogueMovie("A1", "ARCHIVED");

        mockMvc.perform(admin.apply(get("/api/v1/admin/dashboard/summary")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(2))
                .andExpect(jsonPath("$.totalReviews").value(1))
                .andExpect(jsonPath("$.watchlistItems").value(1))
                .andExpect(jsonPath("$.publishedMovies").value(2))
                .andExpect(jsonPath("$.draftMovies").value(1))
                .andExpect(jsonPath("$.archivedMovies").value(1));
    }
}
