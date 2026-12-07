import { apiFetch } from "@/lib/api-client";
import { ensureCsrfToken } from "@/lib/auth-api";
import type {
  CreateReviewRequest,
  MovieReviewsResponseDto,
  ReviewDto,
  UpdateReviewRequest,
} from "@/types/review";

export function fetchMovieReviews(
  tmdbMovieId: number,
  page = 1,
  size = 10,
  signal?: AbortSignal
): Promise<MovieReviewsResponseDto> {
  return apiFetch<MovieReviewsResponseDto>(
    `/movies/${tmdbMovieId}/reviews?page=${page}&size=${size}`,
    { method: "GET", signal }
  );
}

export async function createReview(
  tmdbMovieId: number,
  payload: CreateReviewRequest
): Promise<ReviewDto> {
  await ensureCsrfToken();
  return apiFetch<ReviewDto>(`/movies/${tmdbMovieId}/reviews`, {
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
