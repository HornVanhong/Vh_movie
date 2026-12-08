package com.moviewebsite.api.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** FR-043 / NFR-007 image serving rules and headers (TC-122). */
class CatalogueImageServingIT extends AdminIntegrationTestBase {

    private static final String CSP = "default-src 'none'; sandbox";

    @Test
    void servesPublishedToEveryoneAndDraftsOnlyToAdmins_TC122() throws Exception {
        UUID publishedPoster = insertCatalogueImage(insertCatalogueMovie("Live", "PUBLISHED"), "POSTER");
        UUID draftPoster = insertCatalogueImage(insertCatalogueMovie("Hidden", "DRAFT"), "POSTER");
        UUID archivedPoster = insertCatalogueImage(insertCatalogueMovie("Old", "ARCHIVED"), "POSTER");
        byte[] stored = jdbc.queryForObject(
                "SELECT bytes FROM catalogue_image_data WHERE image_id = ?", byte[].class, publishedPoster);

        mockMvc.perform(get("/api/v1/catalogue/images/" + publishedPoster))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().longValue("Content-Length", stored.length))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition", "inline"))
                .andExpect(header().string("Content-Security-Policy", CSP))
                .andExpect(header().string("Cache-Control", "max-age=300, public"))
                .andExpect(content().bytes(stored));

        Session user = userSession("viewer@example.com");
        Session admin = adminSession("viewer.admin@example.com");
        for (UUID hidden : new UUID[] {draftPoster, archivedPoster}) {
            mockMvc.perform(get("/api/v1/catalogue/images/" + hidden))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("IMAGE_NOT_FOUND"));
            mockMvc.perform(user.apply(get("/api/v1/catalogue/images/" + hidden)))
                    .andExpect(status().isNotFound());
            String cache = mockMvc.perform(admin.apply(get("/api/v1/catalogue/images/" + hidden)))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Security-Policy", CSP))
                    .andReturn().getResponse().getHeader("Cache-Control");
            assertThat(cache).contains("no-store").contains("private").doesNotContain("public");
        }

        for (String id : new String[] {UUID.randomUUID().toString(), "abc"}) {
            mockMvc.perform(get("/api/v1/catalogue/images/" + id))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("IMAGE_NOT_FOUND"));
        }
        // Path traversal never reaches the handler: the request firewall refuses it.
        mockMvc.perform(get("/api/v1/catalogue/images/../../etc/passwd")).andExpect(status().is4xxClientError());
    }
}
