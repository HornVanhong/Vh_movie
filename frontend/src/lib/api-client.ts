import type { ApiErrorResponse } from "@/types/api";

export class ApiClientError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: NonNullable<ApiErrorResponse["fieldErrors"]>;

  constructor(payload: Partial<ApiErrorResponse>, fallbackStatus: number) {
    super(payload.message || "Request failed");
    this.name = "ApiClientError";
    this.status = payload.status ?? fallbackStatus;
    this.code = payload.code ?? "REQUEST_FAILED";
    this.fieldErrors = payload.fieldErrors ?? [];
  }
}

function readCookie(name: string): string | null {
  if (typeof document === "undefined") return null;
  const match = document.cookie
    .split("; ")
    .find((row) => row.startsWith(`${name}=`));
  return match ? decodeURIComponent(match.split("=").slice(1).join("=")) : null;
}

/**
 * Calls the same-origin `/api/v1` proxy, attaching cookies and CSRF header for mutations.
 */
export async function apiFetch<T>(
  path: string,
  init: RequestInit = {}
): Promise<T> {
  const normalizedPath = path.startsWith("/") ? path : `/${path}`;
  const method = (init.method ?? "GET").toUpperCase();
  const headers = new Headers(init.headers);

  // FormData bodies get their multipart boundary from the browser, so no Content-Type is set here.
  if (init.body && !(init.body instanceof FormData) && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }

  if (["POST", "PUT", "PATCH", "DELETE"].includes(method)) {
    const csrfToken = readCookie("XSRF-TOKEN");
    if (csrfToken) {
      headers.set("X-CSRF-TOKEN", csrfToken);
    }
  }

  const response = await fetch(`/api/v1${normalizedPath}`, {
    ...init,
    method,
    headers,
    credentials: "include",
  });

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  const data = text ? (JSON.parse(text) as unknown) : null;

  if (!response.ok) {
    const errorPayload =
      data && typeof data === "object" ? (data as Partial<ApiErrorResponse>) : {};
    throw new ApiClientError(errorPayload, response.status);
  }

  return data as T;
}
