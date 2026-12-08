import { apiFetch } from "@/lib/api-client";
import { ensureCsrfToken } from "@/lib/auth-api";
import type { MovieRef } from "@/types/catalogue";
import type {
  CreateReviewRequest,
  MovieReviewsResponseDto,
  ReviewDto,
  UpdateReviewRequest,
} from "@/types/review";

/** `/movies/{tmdbId}/reviews` or `/catalogue/movies/{uuid}/reviews` (SPEC-007 §3). */
function reviewsPath(ref: MovieRef): string {
  return ref.source === "TMDB"
    ? `/movies/${ref.id}/reviews`
    : `/catalogue/movies/${encodeURIComponent(ref.id)}/reviews`;
}

export function fetchMovieReviews(
  ref: MovieRef,
  page = 1,
  size = 10,
  signal?: AbortSignal
): Promise<MovieReviewsResponseDto> {
  return apiFetch<MovieReviewsResponseDto>(`${reviewsPath(ref)}?page=${page}&size=${size}`, {
    method: "GET",
    signal,
  });
}

export async function createReview(
  ref: MovieRef,
  payload: CreateReviewRequest
): Promise<ReviewDto> {
  await ensureCsrfToken();
  return apiFetch<ReviewDto>(reviewsPath(ref), {
    method: "POST",
    body: JSON.stringify(payload),
  });
}

export async function updateReview(
  reviewId: string,
  payload: UpdateReviewRequest
): Promise<ReviewDto> {
  await ensureCsrfToken();
  return apiFetch<ReviewDto>(`/reviews/${reviewId}`, {
    method: "PATCH",
    body: JSON.stringify(payload),
  });
}

export async function deleteReview(reviewId: string): Promise<void> {
  await ensureCsrfToken();
  return apiFetch<void>(`/reviews/${reviewId}`, {
    method: "DELETE",
  });
}

