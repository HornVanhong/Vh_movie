package com.moviewebsite.api.catalogue.service;

import com.moviewebsite.api.catalogue.domain.ImageKind;
import com.moviewebsite.api.catalogue.dto.AdminMovieDto;
import com.moviewebsite.api.catalogue.dto.CatalogueMovieDetails;
import com.moviewebsite.api.catalogue.error.CatalogueFieldException;
import com.moviewebsite.api.catalogue.error.CatalogueMovieNotFoundException;
import com.moviewebsite.api.catalogue.error.ImageRejectedException;
import com.moviewebsite.api.catalogue.service.ImageSanitizer.SanitizedImage;
import com.moviewebsite.api.movie.error.InvalidMovieRequestException;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * FR-033 upload flow (SPEC-007 §2.6). Runs every check and the bounded decode <em>outside</em> any
 * transaction, so no row lock is held while an image is decoded, then hands the clean copy to the
 * transactional {@link CatalogueAdminService#storeImage}.
 */
@Service
public class CatalogueImageUploader {

    private static final int MAX_CREDIT_LENGTH = 200;

    private final CatalogueAdminService adminService;
    private final ImageSanitizer sanitizer;

    public CatalogueImageUploader(CatalogueAdminService adminService, ImageSanitizer sanitizer) {
        this.adminService = adminService;
        this.sanitizer = sanitizer;
    }

    /** Order: size → rights → credit → entry exists → signature, type, header dimensions, decode → store. */
    public AdminMovieDto upload(
            UUID actorId, UUID id, ImageKind kind, byte[] bytes, long declaredSize,
            String declaredContentType, String rightsConfirmed, String credit) {
        if (declaredSize > ImageSanitizer.MAX_BYTES || (bytes != null && bytes.length > ImageSanitizer.MAX_BYTES)) {
            throw new ImageRejectedException(ImageRejectedException.Reason.TOO_LARGE);
        }
        if (rightsConfirmed == null || !"true".equalsIgnoreCase(rightsConfirmed.trim())) {
            throw new InvalidMovieRequestException(
                    "RIGHTS_CONFIRMATION_REQUIRED", "Confirm that VH Movie has the right to use this image");
        }
        String trimmedCredit = CatalogueMovieDetails.trimToNull(credit);
        if (trimmedCredit != null && trimmedCredit.length() > MAX_CREDIT_LENGTH) {
            throw new CatalogueFieldException("credit", "credit must not exceed " + MAX_CREDIT_LENGTH + " characters");
        }
        if (!adminService.exists(id)) {
            throw new CatalogueMovieNotFoundException();
        }
        SanitizedImage clean = sanitizer.sanitize(bytes, declaredContentType);
        return adminService.storeImage(actorId, id, kind, clean, trimmedCredit);
    }
}
