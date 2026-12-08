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
import type {
  AdminMovieDto,
  AdminMovieFilters,
  AdminMovieListItemDto,
  CatalogueMovieInput,
  CatalogueMovieStatus,
  ImageKind,
} from "@/types/catalogue";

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

// ---- Catalogue movies (SPEC-007 §3) ----

export function fetchAdminMovies(
  filters: AdminMovieFilters,
  page: number,
  signal?: AbortSignal
): Promise<PagedResponse<AdminMovieListItemDto>> {
  return apiFetch(`/admin/movies?${query({ ...filters, page, size: ADMIN_PAGE_SIZE })}`, { signal });
}

export function fetchAdminMovie(id: string, signal?: AbortSignal): Promise<AdminMovieDto> {
  return apiFetch<AdminMovieDto>(`/admin/movies/${encodeURIComponent(id)}`, { signal });
}

export async function createAdminMovie(input: CatalogueMovieInput): Promise<AdminMovieDto> {
  await ensureCsrfToken();
  return apiFetch<AdminMovieDto>("/admin/movies", { method: "POST", body: JSON.stringify(input) });
}

export async function updateAdminMovie(
  id: string,
  input: CatalogueMovieInput,
  version: number
): Promise<AdminMovieDto> {
  await ensureCsrfToken();
  return apiFetch<AdminMovieDto>(`/admin/movies/${encodeURIComponent(id)}`, {
    method: "PUT",
    body: JSON.stringify({ ...input, version }),
  });
}

/** Multipart upload; the browser sets the boundary. The backend validates and re-encodes the image. */
export async function uploadAdminMovieImage(
  id: string,
  kind: ImageKind,
  file: File,
  credit: string | null
): Promise<AdminMovieDto> {
  await ensureCsrfToken();
  const body = new FormData();
  body.append("file", file);
  body.append("rightsConfirmed", "true");
  if (credit) body.append("credit", credit);
  return apiFetch<AdminMovieDto>(`/admin/movies/${encodeURIComponent(id)}/images/${kind}`, {
    method: "PUT",
    body,
  });
}

export async function removeAdminMovieImage(id: string, kind: ImageKind): Promise<AdminMovieDto> {
  await ensureCsrfToken();
  return apiFetch<AdminMovieDto>(`/admin/movies/${encodeURIComponent(id)}/images/${kind}`, {
    method: "DELETE",
  });
}

export async function updateAdminMovieStatus(
  id: string,
  status: CatalogueMovieStatus,
  reason: string,
  version: number
): Promise<AdminMovieDto> {
  await ensureCsrfToken();
  return apiFetch<AdminMovieDto>(`/admin/movies/${encodeURIComponent(id)}/status`, {
    method: "PATCH",
    body: JSON.stringify({ status, reason, version }),
  });
}

export async function deleteAdminMovie(id: string, reason: string): Promise<void> {
  await ensureCsrfToken();
  return apiFetch<void>(`/admin/movies/${encodeURIComponent(id)}`, {
    method: "DELETE",
    body: JSON.stringify({ reason }),
  });
}
