import type { UserRole } from "@/types/auth";
import type { CatalogueMovieStatus, MovieSource } from "@/types/catalogue";

export type UserStatus = "ACTIVE" | "SUSPENDED";
export type ReviewVisibility = "VISIBLE" | "HIDDEN";
export type AuditAction =
  | "ADMIN_BOOTSTRAPPED"
  | "USER_SUSPENDED"
  | "USER_REACTIVATED"
  | "REVIEW_HIDDEN"
  | "REVIEW_RESTORED"
  | "MOVIE_CREATED"
  | "MOVIE_UPDATED"
  | "MOVIE_PUBLISHED"
  | "MOVIE_ARCHIVED"
  | "MOVIE_RESTORED"
  | "MOVIE_DELETED";
export type AuditTargetType = "USER" | "REVIEW" | "MOVIE";

export interface AdminSummaryDto {
  totalUsers: number;
  activeUsers: number;
  suspendedUsers: number;
  adminUsers: number;
  totalReviews: number;
  visibleReviews: number;
  hiddenReviews: number;
  watchlistItems: number;
  usersWithWatchlistItems: number;
  publishedMovies: number;
  draftMovies: number;
  archivedMovies: number;
  generatedAt: string;
}

export interface AdminUserDto {
  id: string;
  email: string;
  displayName: string;
  role: UserRole;
  status: UserStatus;
  createdAt: string;
}

export interface AdminReviewDto {
  id: string;
  movieSource: MovieSource;
  tmdbMovieId: number | null;
  catalogueMovieId: string | null;
  catalogueMovieTitle: string | null;
  catalogueMovieStatus: CatalogueMovieStatus | null;
  authorId: string;
  authorDisplayName: string;
  rating: number;
  content: string | null;
  visibility: ReviewVisibility;
  hiddenAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface AuditEntryDto {
  id: string;
  actorId: string | null;
  action: AuditAction;
  targetType: AuditTargetType;
  targetId: string;
  reason: string | null;
  beforeState: string | null;
  afterState: string | null;
  /** Field names changed by MOVIE_UPDATED and image changes; never values. */
  changedFields: string[];
  createdAt: string;
}

export interface AdminUserFilters {
  q?: string;
  status?: UserStatus;
  role?: UserRole;
}

export interface AdminReviewFilters {
  visibility?: "ALL" | ReviewVisibility;
  tmdbMovieId?: number;
  catalogueMovieId?: string;
  authorId?: string;
}

export interface AuditLogFilters {
  action?: AuditAction;
  targetType?: AuditTargetType;
  targetId?: string;
  actorId?: string;
}
