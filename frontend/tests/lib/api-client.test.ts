import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiFetch, ApiClientError } from "@/lib/api-client";

describe("apiFetch (SPEC-001)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    Object.defineProperty(document, "cookie", {
      writable: true,
      value: "XSRF-TOKEN=test-csrf-token",
    });
  });

  it("attaches X-CSRF-TOKEN and credentials on mutating requests", async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      })
    );
    vi.stubGlobal("fetch", fetchMock);

    await apiFetch("/users/me/watchlist", {
      method: "POST",
      body: JSON.stringify({ tmdbMovieId: 550 }),
    });

    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(url).toBe("/api/v1/users/me/watchlist");
    expect(init.credentials).toBe("include");
    const headers = init.headers as Headers;
    expect(headers.get("X-CSRF-TOKEN")).toBe("test-csrf-token");
    expect(headers.get("Content-Type")).toBe("application/json");
  });

  it("throws ApiClientError with structured backend fields", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            status: 400,
            code: "VALIDATION_ERROR",
            message: "Invalid input",
            path: "/api/v1/auth/register",
            fieldErrors: [{ field: "email", message: "invalid" }],
          }),
          { status: 400 }
        )
      )
    );

    await expect(apiFetch("/auth/register", { method: "POST" })).rejects.toThrow(
      ApiClientError
    );
  });
});
