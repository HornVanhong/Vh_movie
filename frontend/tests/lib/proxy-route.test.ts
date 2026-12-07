import { NextRequest } from "next/server";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { GET, POST } from "@/app/api/v1/[...path]/route";

describe("Next.js /api/v1 proxy route handler (TC-004)", () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    process.env.BACKEND_INTERNAL_URL = "http://127.0.0.1:18080";
  });

  it("forwards Cookie and X-CSRF-TOKEN headers and preserves multiple Set-Cookie headers", async () => {
    const fetchMock = vi.fn().mockImplementation(async () => {
      const headers = new Headers({ "Content-Type": "application/json" });
      headers.append("set-cookie", "access_token=jwt123; Path=/api/v1; HttpOnly; SameSite=Lax");
      headers.append("set-cookie", "refresh_token=ref456; Path=/api/v1/auth; HttpOnly; SameSite=Lax");
      headers.append("set-cookie", "XSRF-TOKEN=csrf789; Path=/; SameSite=Lax");
      return new Response(JSON.stringify({ id: "u1" }), { status: 200, headers });
    });
    vi.stubGlobal("fetch", fetchMock);

    const request = new NextRequest("http://127.0.0.1:3000/api/v1/auth/refresh?foo=bar", {
      method: "POST",
      headers: {
        cookie: "refresh_token=ref0; XSRF-TOKEN=csrf789",
        "x-csrf-token": "csrf789",
        "content-type": "application/json",
      },
      body: JSON.stringify({}),
    });

    const response = await POST(request, {
      params: Promise.resolve({ path: ["auth", "refresh"] }),
    });

    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [targetUrl, init] = fetchMock.mock.calls[0];
    expect(String(targetUrl)).toBe("http://127.0.0.1:18080/api/v1/auth/refresh?foo=bar");
    expect((init.headers as Headers).get("cookie")).toBe(
      "refresh_token=ref0; XSRF-TOKEN=csrf789"
    );
    expect((init.headers as Headers).get("x-csrf-token")).toBe("csrf789");

    expect(response.status).toBe(200);
    const returnedCookies = response.headers.getSetCookie();
    expect(returnedCookies).toHaveLength(3);
    expect(returnedCookies[0]).toContain("access_token=jwt123");
    expect(returnedCookies[1]).toContain("refresh_token=ref456");
    expect(returnedCookies[2]).toContain("XSRF-TOKEN=csrf789");
  });

  it("rejects path traversal segments cleanly", async () => {
    const request = new NextRequest("http://127.0.0.1:3000/api/v1/..%2Fsecret", {
      method: "GET",
    });
    const response = await GET(request, {
      params: Promise.resolve({ path: ["..", "secret"] }),
    });
    expect(response.status).toBe(400);
  });
});
