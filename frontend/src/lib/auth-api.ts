import { apiFetch } from "@/lib/api-client";
import type { LoginRequest, RegisterRequest, UserProfileDto } from "@/types/auth";

function hasCsrfCookie(): boolean {
  if (typeof document === "undefined") return false;
  return document.cookie.split("; ").some((row) => row.startsWith("XSRF-TOKEN="));
}

/** Ensures the CSRF cookie is present before issuing cookie-authenticated mutations. */
export async function ensureCsrfToken(): Promise<void> {
  if (!hasCsrfCookie()) {
    await apiFetch<void>("/auth/csrf", { method: "GET" });
  }
}

export function registerUser(payload: RegisterRequest): Promise<UserProfileDto> {
  return apiFetch<UserProfileDto>("/auth/register", {
    method: "POST",
    body: JSON.stringify(payload),
  });
}

export function loginUser(payload: LoginRequest): Promise<UserProfileDto> {
  return apiFetch<UserProfileDto>("/auth/login", {
    method: "POST",
    body: JSON.stringify(payload),
  });
}

export async function refreshSession(): Promise<UserProfileDto> {
  await ensureCsrfToken();
  return apiFetch<UserProfileDto>("/auth/refresh", {
    method: "POST",
  });
}

export async function logoutUser(): Promise<void> {
  await ensureCsrfToken();
  return apiFetch<void>("/auth/logout", {
    method: "POST",
  });
}

export function fetchCurrentUser(): Promise<UserProfileDto> {
  return apiFetch<UserProfileDto>("/users/me", { method: "GET" });
}
