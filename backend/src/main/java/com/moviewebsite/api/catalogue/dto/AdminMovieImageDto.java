package com.moviewebsite.api.catalogue.dto;

import com.moviewebsite.api.catalogue.domain.CatalogueMovieImageEntity;

/** Admin view of one stored image (FR-033). */
public record AdminMovieImageDto(String url, String contentType, int width, int height, int byteSize, String credit) {

    public static AdminMovieImageDto from(CatalogueMovieImageEntity image) {
        if (image == null) {
            return null;
        }
        return new AdminMovieImageDto(
                CatalogueImageUrls.of(image.getId()), image.getContentType(),
                image.getWidth(), image.getHeight(), image.getByteSize(), image.getCredit());
    }
}
