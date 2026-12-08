import { apiFetch } from "@/lib/api-client";
import { ensureCsrfToken } from "@/lib/auth-api";
import type { PagedResponse } from "@/types/api";
import type {
  AdminReviewDto,
  AdminReviewFilters,
  AdminSummaryDto,
  AdminUserDto,
  AdminUserFilters,
  AuditEntryDto,
  AuditLogFilters,
  ReviewVisibility,
  UserStatus,
} from "@/types/admin";

/** Admin API calls (SPEC-006 §3). The backend enforces access; these only call it. */

export const ADMIN_PAGE_SIZE = 20;

function query(params: Record<string, string | number | undefined>): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== "") search.set(key, String(value));
  }
  return search.toString();
}

export function fetchAdminSummary(signal?: AbortSignal): Promise<AdminSummaryDto> {
  return apiFetch<AdminSummaryDto>("/admin/dashboard/summary", { signal });
}

export function fetchAdminUsers(
  filters: AdminUserFilters,
  page: number,
  signal?: AbortSignal
): Promise<PagedResponse<AdminUserDto>> {
  return apiFetch(`/admin/users?${query({ ...filters, page, size: ADMIN_PAGE_SIZE })}`, { signal });
}

export async function updateUserStatus(
  userId: string,
  status: UserStatus,
  reason: string
): Promise<AdminUserDto> {
  await ensureCsrfToken();
  return apiFetch<AdminUserDto>(`/admin/users/${encodeURIComponent(userId)}/status`, {
    method: "PATCH",
    body: JSON.stringify({ status, reason }),
  });
}

export function fetchAdminReviews(
  filters: AdminReviewFilters,
  page: number,
  signal?: AbortSignal
): Promise<PagedResponse<AdminReviewDto>> {
  return apiFetch(`/admin/reviews?${query({ ...filters, page, size: ADMIN_PAGE_SIZE })}`, { signal });
}

export async function updateReviewVisibility(
  reviewId: string,
  visibility: ReviewVisibility,
  reason: string
): Promise<AdminReviewDto> {
  await ensureCsrfToken();
  return apiFetch<AdminReviewDto>(`/admin/reviews/${encodeURIComponent(reviewId)}/visibility`, {
    method: "PATCH",
    body: JSON.stringify({ visibility, reason }),
  });
}

export function fetchAuditLog(
  filters: AuditLogFilters,
  page: number,
  signal?: AbortSignal
): Promise<PagedResponse<AuditEntryDto>> {
  return apiFetch(`/admin/audit-log?${query({ ...filters, page, size: ADMIN_PAGE_SIZE })}`, { signal });
}
