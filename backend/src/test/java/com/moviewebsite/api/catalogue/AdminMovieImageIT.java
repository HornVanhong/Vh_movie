package com.moviewebsite.api.catalogue;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.moviewebsite.api.catalogue.service.ImageSanitizer;
import com.moviewebsite.api.support.AdminIntegrationTestBase;
import com.moviewebsite.api.support.AuthTestClient.Session;
import com.moviewebsite.api.support.TestImages;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** FR-033 / NFR-007 artwork upload, replace and remove through the API (TC-110–TC-112). */
class AdminMovieImageIT extends AdminIntegrationTestBase {

    private Session admin;
    private UUID movie;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminSession("artwork.admin@example.com");
        movie = createMovie(admin, "Artwork");
    }

    @Test
    void uploadStripsMetadataAndReplacementRetiresOldUrl_TC110() throws Exception {
        String first = mockMvc.perform(admin.apply(imageUpload(
                        movie, "poster", TestImages.jpegWithMetadata(1200, 1800), "image/jpeg", "true", "  Studio X  ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.poster.width").value(1200))
                .andExpect(jsonPath("$.poster.height").value(1800))
                .andExpect(jsonPath("$.poster.contentType").value("image/jpeg"))
                .andExpect(jsonPath("$.poster.credit").value("Studio X"))
                .andExpect(jsonPath("$.version").value(1))
                .andReturn().getResponse().getContentAsString();
        String firstUrl = JsonPath.read(first, "$.poster.url");

        byte[] served = mockMvc.perform(admin.apply(get(firstUrl)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(TestImages.jpegMarkers(served)).doesNotContain(0xE1, 0xE2, 0xED, 0xFE);
        assertThat(new String(served, StandardCharsets.ISO_8859_1)).doesNotContain("GPSLatitude", "secret-xmp", "secret-comment");
        assertThat(jdbc.queryForObject(
                "SELECT changed_fields FROM admin_audit_log WHERE action = 'MOVIE_UPDATED'", String.class))
                .isEqualTo("poster");

        String second = mockMvc.perform(admin.apply(imageUpload(
                        movie, "poster", TestImages.png(600, 900), "image/png", "true", null)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat((String) JsonPath.read(second, "$.poster.url")).isNotEqualTo(firstUrl);
        mockMvc.perform(admin.apply(get(firstUrl)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("IMAGE_NOT_FOUND"));
        mockMvc.perform(admin.apply(get((String) JsonPath.read(second, "$.poster.url")))).andExpect(status().isOk());
        assertThat(auditCount("MOVIE_UPDATED")).isEqualTo(2);
        assertThat(imageRows()).isEqualTo(1);
    }

    @Test
    void rightsCreditAndRemovalRules_TC111() throws Exception {
        byte[] jpeg = TestImages.jpeg(40, 60);
        mockMvc.perform(admin.apply(imageUpload(movie, "poster", jpeg, "image/jpeg", null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RIGHTS_CONFIRMATION_REQUIRED"));
        mockMvc.perform(admin.apply(imageUpload(movie, "poster", jpeg, "image/jpeg", "false", null)))
                .andExpect(jsonPath("$.code").value("RIGHTS_CONFIRMATION_REQUIRED"));
        mockMvc.perform(admin.apply(imageUpload(movie, "poster", jpeg, "image/jpeg", "true", "c".repeat(201))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("credit"));
        assertThat(imageRows()).isZero();
        assertThat(auditCount("MOVIE_UPDATED")).isZero();

        UUID published = insertCatalogueMovie("Live", "PUBLISHED");
        UUID poster = insertCatalogueImage(published, "POSTER");
        UUID backdrop = insertCatalogueImage(published, "BACKDROP");
        mockMvc.perform(admin.apply(delete("/api/v1/admin/movies/" + published + "/images/poster")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("POSTER_REQUIRED_WHILE_PUBLISHED"));
        mockMvc.perform(get("/api/v1/catalogue/images/" + poster)).andExpect(status().isOk());

        mockMvc.perform(admin.apply(delete("/api/v1/admin/movies/" + published + "/images/backdrop")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.backdrop").doesNotExist())
                .andExpect(jsonPath("$.poster.url").value("/api/v1/catalogue/images/" + poster));
        mockMvc.perform(get("/api/v1/catalogue/images/" + backdrop)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject(
                "SELECT changed_fields FROM admin_audit_log WHERE action = 'MOVIE_UPDATED'", String.class))
                .isEqualTo("backdrop");

        mockMvc.perform(admin.apply(delete("/api/v1/admin/movies/" + published + "/images/backdrop")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("IMAGE_NOT_FOUND"));
        mockMvc.perform(admin.apply(delete("/api/v1/admin/movies/" + published + "/images/trailer")))
                .andExpect(status().isNotFound());
        mockMvc.perform(admin.apply(imageUpload(UUID.randomUUID(), "poster", jpeg, "image/jpeg", "true", null)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MOVIE_NOT_FOUND"));
    }

    @Test
    void rejectedFilesStoreNothing_TC112() throws Exception {
        byte[] jpeg = TestImages.jpeg(64, 64);
        expectRejected(TestImages.paddedTo(jpeg, ImageSanitizer.MAX_BYTES + 1), "image/jpeg", 413, "IMAGE_TOO_LARGE");
        expectRejected(TestImages.SVG, "image/svg+xml", 415, "UNSUPPORTED_IMAGE_TYPE");
        expectRejected(TestImages.GIF, "image/gif", 415, "UNSUPPORTED_IMAGE_TYPE");
        expectRejected(TestImages.HTML, "image/png", 415, "UNSUPPORTED_IMAGE_TYPE");
        expectRejected(TestImages.png(10, 10), "image/jpeg", 415, "IMAGE_TYPE_MISMATCH");
        expectRejected(TestImages.pngHeaderWithGarbage(4097, 100), "image/png", 400, "IMAGE_DIMENSIONS_INVALID");
        expectRejected(TestImages.pngHeaderWithGarbage(0, 0), "image/png", 400, "IMAGE_DIMENSIONS_INVALID");
        byte[] big = TestImages.jpeg(300, 300);
        expectRejected(TestImages.truncated(big, big.length / 2), "image/jpeg", 400, "IMAGE_UNREADABLE");
        assertThat(imageRows()).isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM catalogue_image_data", Integer.class)).isZero();
        assertThat(auditCount("MOVIE_UPDATED")).isZero();
        assertThat(movieVersion(movie)).isZero();

        mockMvc.perform(admin.apply(imageUpload(
                        movie, "poster", TestImages.paddedTo(jpeg, ImageSanitizer.MAX_BYTES), "image/jpeg", "true", null)))
                .andExpect(status().isOk());
        mockMvc.perform(admin.apply(imageUpload(
                        movie, "backdrop", TestImages.png(4096, 4096), "image/png", "true", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.backdrop.width").value(4096));
        assertThat(imageRows()).isEqualTo(2);
    }

    private void expectRejected(byte[] bytes, String contentType, int httpStatus, String code) throws Exception {
        mockMvc.perform(admin.apply(imageUpload(movie, "poster", bytes, contentType, "true", null)))
                .andExpect(status().is(httpStatus))
                .andExpect(jsonPath("$.code").value(code));
    }

    private int imageRows() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM catalogue_movie_images", Integer.class);
    }
}
