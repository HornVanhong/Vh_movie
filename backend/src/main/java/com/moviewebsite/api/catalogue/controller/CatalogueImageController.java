package com.moviewebsite.api.catalogue.controller;

import com.moviewebsite.api.catalogue.error.CatalogueImageNotFoundException;
import com.moviewebsite.api.catalogue.service.CatalogueIds;
import com.moviewebsite.api.catalogue.service.CatalogueService;
import com.moviewebsite.api.catalogue.service.CatalogueService.ServedImage;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Serves stored artwork (FR-043, SPEC-007 §2.10). Bytes are always the sanitized JPEG copy. */
@RestController
public class CatalogueImageController {

    static final String IMAGE_CSP = "default-src 'none'; sandbox";

    private final CatalogueService catalogueService;

    public CatalogueImageController(CatalogueService catalogueService) {
        this.catalogueService = catalogueService;
    }

    @GetMapping("/api/v1/catalogue/images/{imageId}")
    public ResponseEntity<byte[]> image(@PathVariable String imageId, Authentication authentication) {
        ServedImage image = catalogueService.image(
                CatalogueIds.parse(imageId, CatalogueImageNotFoundException::new), isAdmin(authentication));
        CacheControl cache = image.publiclyVisible()
                ? CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic()
                : CacheControl.noStore().cachePrivate();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .contentLength(image.bytes().length)
                .cacheControl(cache)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("Content-Security-Policy", IMAGE_CSP)
                .header("X-Content-Type-Options", "nosniff")
                .body(image.bytes());
    }

    private static boolean isAdmin(Authentication authentication) {
        return authentication != null
                && authentication.isAuthenticated()
                && authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
