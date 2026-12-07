package com.moviewebsite.api.review.dto;

import com.moviewebsite.api.common.dto.PagedResponse;

/** Public aggregate rating summary paired with a page of reviews for one movie. */
public record MovieReviewsResponseDto(
        Double averageRating,
        long reviewCount,
        PagedResponse<ReviewDto> reviews
) {}
