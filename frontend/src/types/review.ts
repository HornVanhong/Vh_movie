import type { PagedResponse } from "@/types/api";

export interface ReviewDto {
  id: string;
  tmdbMovieId: number;
  authorDisplayName: string;
  rating: number;
  content: string | null;
  createdAt: string;
  updatedAt: string;
  isOwner: boolean;
  /** True only on the viewer's own review when a moderator has hidden it (FR-026). */
  hiddenByModerator: boolean;
}

export interface MovieReviewsResponseDto {
  averageRating: number | null;
  reviewCount: number;
  reviews: PagedResponse<ReviewDto>;
}

export interface CreateReviewRequest {
  rating: number;
  content: string | null;
}

export interface UpdateReviewRequest {
  rating?: number;
  content?: string | null;
}
