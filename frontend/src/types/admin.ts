import type { UserRole } from "@/types/auth";

export type UserStatus = "ACTIVE" | "SUSPENDED";
export type ReviewVisibility = "VISIBLE" | "HIDDEN";
export type AuditAction =
  | "ADMIN_BOOTSTRAPPED"
  | "USER_SUSPENDED"
  | "USER_REACTIVATED"
  | "REVIEW_HIDDEN"
  | "REVIEW_RESTORED";
export type AuditTargetType = "USER" | "REVIEW";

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
  tmdbMovieId: number;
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
  authorId?: string;
}

export interface AuditLogFilters {
  action?: AuditAction;
  targetType?: AuditTargetType;
  targetId?: string;
  actorId?: string;
}
